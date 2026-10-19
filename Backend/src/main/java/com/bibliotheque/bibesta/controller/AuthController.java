package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.auth.LoginRequest;
import com.bibliotheque.bibesta.dto.auth.LoginResponse;
import com.bibliotheque.bibesta.model.Utilisateur;
import com.bibliotheque.bibesta.repository.UtilisateurRepository;
import com.bibliotheque.bibesta.security.ClientIpResolver;
import com.bibliotheque.bibesta.security.JwtUtil;
import com.bibliotheque.bibesta.service.LoginAttemptService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {

        private final UtilisateurRepository utilisateurRepository;
        private final JwtUtil jwtUtil;
        private final PasswordEncoder passwordEncoder;
        private final LoginAttemptService loginAttemptService;

        // Hash BCrypt factice, généré une seule fois à l'init (P2.7) :
        // sert uniquement à égaliser le temps de réponse quand l'identifiant
        // n'existe pas (évite le timing side-channel), sans secret hardcodé.
        private final String dummyBcrypt;

        public AuthController(UtilisateurRepository utilisateurRepository,
                        JwtUtil jwtUtil, PasswordEncoder passwordEncoder,
                        LoginAttemptService loginAttemptService) {
                this.utilisateurRepository = utilisateurRepository;
                this.jwtUtil = jwtUtil;
                this.passwordEncoder = passwordEncoder;
                this.loginAttemptService = loginAttemptService;
                this.dummyBcrypt = passwordEncoder.encode(
                                java.util.UUID.randomUUID().toString());
        }

        // Un hash SHA-256 hexadécimal fait toujours 64 caractères [0-9a-f].
        // Sert uniquement à détecter les anciens comptes pour migration transparente.
        private static boolean estAncienHashSha256(String hash) {
                return hash != null && hash.matches("[0-9a-f]{64}");
        }

        // Vérifie un mot de passe contre un ancien hash SHA-256 (rétrocompatibilité
        // le temps de la migration). À supprimer une fois tous les comptes migrés.
        private static boolean ancienHashSha256Valide(String motDePasseClair, String hashAttendu) {
                return com.bibliotheque.bibesta.security.HashUtil.sha256(motDePasseClair).equals(hashAttendu);
        }

        // POST /api/auth/login
        // Sécurité : on ne distingue PAS "identifiant inconnu" de "mot de passe faux"
        // (même statut 401, même message, temps de réponse comparable) pour éviter
        // l'énumération des comptes.
        //
        // P2.4.1 : anti-brute-force par IP ET par identifiant (LoginAttemptService),
        // plus un plancher de temps de réponse (timing uniforme).
        @PostMapping("/login")
        public ResponseEntity<?> login(@RequestBody LoginRequest request,
                        HttpServletRequest httpRequest) {

                long debutNanos = System.nanoTime();
                String ip = ClientIpResolver.resoudre(httpRequest);

                // 0. La clé (IP ou identifiant) est-elle en période de blocage ?
                long secondesRestantes = loginAttemptService
                                .secondesRestantes(ip, request.identifiant());
                if (secondesRestantes > 0) {
                        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                                        .header(HttpHeaders.RETRY_AFTER, String.valueOf(secondesRestantes))
                                        .body("Trop de tentatives. Réessayez dans "
                                                        + secondesRestantes + " seconde(s).");
                }

                // 1. Cherche l'utilisateur par identifiant
                Utilisateur utilisateur = utilisateurRepository
                                .findByIdentifiant(request.identifiant())
                                .orElse(null);

                // 1.1 Hash factice comparé même si l'utilisateur n'existe pas :
                // égalise le temps de réponse et évite le "timing side-channel".
                String hashEnBase = (utilisateur != null) ? utilisateur.getMotDePasse() : null;
                boolean utilisateurTrouve = utilisateur != null;

                // 2. Vérifie le mot de passe
                boolean motDePasseValide;
                if (estAncienHashSha256(hashEnBase)) {
                        // Migration transparente : dernière vérification avec l'ancien algo,
                        // puis re-hash immédiat en BCrypt. Après ce login, plus de SHA-256 en base
                        // pour ce compte.
                        motDePasseValide = ancienHashSha256Valide(request.motDePasse(), hashEnBase);
                        if (utilisateurTrouve && motDePasseValide) {
                                utilisateur.setMotDePasse(passwordEncoder.encode(request.motDePasse()));
                                utilisateurRepository.save(utilisateur);
                        }
                } else if (utilisateurTrouve) {
                        motDePasseValide = passwordEncoder.matches(request.motDePasse(), hashEnBase);
                } else {
                        motDePasseValide = passwordEncoder.matches(
                                        request.motDePasse(),
                                        dummyBcrypt);
                }

                // P2.6 : réponse 401 UNIFORME quel que soit le motif d'échec
                // (identifiant inconnu, mot de passe faux, compte inactif/verrouillé).
                // Un 403 distinct révélerait l'existence et l'état du compte.
                boolean compteActif = utilisateurTrouve &&
                                utilisateur.getStatut() == Utilisateur.Statut.ACTIF;

                if (!utilisateurTrouve || !motDePasseValide || !compteActif) {
                        // P2.4.1 : comptabilise l'échec (IP + identifiant) puis
                        // égalise le temps de réponse avant de renvoyer le 401.
                        loginAttemptService.enregistrerEchec(ip, request.identifiant());
                        loginAttemptService.egaliserTempsReponse(debutNanos);
                        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                                        .body("Identifiant ou mot de passe incorrect");
                }

                // P2.4.1 : login réussi → on remet les compteurs à zéro.
                loginAttemptService.reinitialiser(ip, request.identifiant());

                // 3. Génère le token JWT
                String token = jwtUtil.genererToken(
                                utilisateur.getIdentifiant(),
                                utilisateur.getRole().name(),
                                utilisateur.getId(),
                                utilisateur.getNom(),
                                utilisateur.getPrenom());

                // 4. Retourne le token et les infos
                LoginResponse reponse = new LoginResponse(
                                token,
                                utilisateur.getRole().name(),
                                utilisateur.getNom(),
                                utilisateur.getPrenom(),
                                utilisateur.getIdentifiant(),
                                utilisateur.getId());

                return ResponseEntity.ok(reponse);
        }

}