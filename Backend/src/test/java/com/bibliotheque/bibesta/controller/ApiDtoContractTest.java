package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.model.*;
import com.bibliotheque.bibesta.repository.*;
import com.bibliotheque.bibesta.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GARDE-FOU CONTRAT API (P2.2) — « aucune LazyInitializationException avec
 * spring.jpa.open-in-view=false ».
 *
 * Le test traverse la vraie chaîne HTTP (MockMvc + filtres de sécurité + JWT) :
 * Spring sérialise donc les DTOs APRÈS la fermeture de la transaction, comme en
 * production. Si un DTO touche une relation lazy non chargée par
 * @EntityGraph / JOIN FETCH, la réponse part en 500
 * (JsonMappingException / LazyInitializationException) et le test échoue.
 *
 * Les jsonPath vérifient en plus que le JSON exposé correspond bien à ce que
 * le frontend Angular lit déjà (frontend/src/app/core/models/entities.model.ts).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiDtoContractTest {

    private static final String IDENTIFIANT_TEST = "awa-api-contract";
    private static final String IDENTIFIANT_BIBLIO = "biblio-api-contract";
    private static final String ISBN_TEST = "9782264012455";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;

    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private LivreRepository livreRepository;
    @Autowired private ExemplaireRepository exemplaireRepository;
    @Autowired private EmpruntRepository empruntRepository;
    @Autowired private AmendeRepository amendeRepository;
    @Autowired private AbonnementRepository abonnementRepository;
    @Autowired private PaiementRepository paiementRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private HistoriqueRepository historiqueRepository;

    private Integer utilisateurId;
    private String tokenBiblio;

    @BeforeEach
    void seed() {
        // Le JwtFilter relit l'utilisateur en base à partir du claim "id" et
        // exige un compte ACTIF : le token doit donc porter l'id d'un vrai
        // bibliothécaire semé ci-dessous (sinon → 403).
        Utilisateur biblio = utilisateurRepository.findByIdentifiant(IDENTIFIANT_BIBLIO)
                .orElseGet(() -> {
                    Utilisateur b = new Utilisateur();
                    b.setNom("Admin");
                    b.setPrenom("Bibliotheque");
                    b.setDateNaissance(LocalDate.of(1980, 1, 1));
                    b.setSexe("M");
                    b.setEmail("biblio.api@test.sn");
                    b.setIdentifiant(IDENTIFIANT_BIBLIO);
                    b.setMotDePasse("hash-factice");
                    b.setRole(Utilisateur.Role.BIBLIOTHECAIRE);
                    b.setStatut(Utilisateur.Statut.ACTIF);
                    return utilisateurRepository.save(b);
                });
        tokenBiblio = "Bearer " + jwtUtil.genererToken(
                biblio.getIdentifiant(),
                biblio.getRole().name(),
                biblio.getId(),
                biblio.getNom(),
                biblio.getPrenom());

        Optional<Utilisateur> existant = utilisateurRepository.findByIdentifiant(IDENTIFIANT_TEST);
        if (existant.isPresent()) {
            utilisateurId = existant.get().getId();
            return;
        }

        Utilisateur u = new Utilisateur();
        u.setNom("Ndiaye");
        u.setPrenom("Moussa");
        u.setDateNaissance(LocalDate.of(1999, 5, 12));
        u.setSexe("M");
        u.setEmail("moussa.api@test.sn");
        u.setIdentifiant(IDENTIFIANT_TEST);
        u.setMotDePasse("hash-factice");
        u.setRole(Utilisateur.Role.ETUDIANT);
        u.setStatut(Utilisateur.Statut.ACTIF);
        utilisateurId = utilisateurRepository.save(u).getId();

        Livre l = new Livre();
        l.setTitre("L'Aventure ambiguë");
        l.setAuteur("Cheikh Hamidou Kane");
        l.setIsbn(ISBN_TEST);
        l.setActif(true);
        l = livreRepository.save(l);

        Exemplaire x = new Exemplaire();
        x.setNumExemplaire("API-EX-1");
        x.setLivre(l);
        x = exemplaireRepository.save(x);

        Emprunt e = new Emprunt();
        e.setUtilisateur(u);
        e.setExemplaire(x);
        e.setDateDebut(LocalDate.now().minusDays(20));
        e.setDateRetourPrevue(LocalDate.now().minusDays(6));
        e.setStatut(Emprunt.Statut.EN_RETARD);
        e = empruntRepository.save(e);

        Amende a = new Amende();
        a.setEmprunt(e);
        a.setMontant(new BigDecimal("600"));
        a.setDate(LocalDate.now());
        a.setRaison("Retard de 6 jours");
        a.setStatut(Amende.Statut.EN_ATTENTE);
        a = amendeRepository.save(a);

        Abonnement ab = new Abonnement();
        ab.setUtilisateur(u);
        ab.setType("MENSUEL");
        ab.setDateDebut(LocalDate.now().minusDays(10));
        ab.setDateFin(LocalDate.now().plusDays(20));
        ab.setMontant(new BigDecimal("2000"));
        ab.setStatutPaiement(Abonnement.StatutPaiement.PAYE);
        abonnementRepository.save(ab);

        Paiement p = new Paiement();
        p.setAmende(a);
        p.setMontant(new BigDecimal("600"));
        p.setDatePaiement(LocalDate.now());
        p.setMethodePaiement(Paiement.MethodePaiement.ESPECES);
        p.setStatut(Paiement.Statut.EFFECTUE);
        paiementRepository.save(p);

        Reservation r = new Reservation();
        r.setUtilisateur(u);
        r.setLivre(l);
        r.setDateReservation(LocalDate.now());
        r.setStatut(Reservation.Statut.EN_ATTENTE);
        r = reservationRepository.save(r);

        Notification n = new Notification();
        n.setUtilisateur(u);
        n.setType(Notification.Type.RETARD);
        n.setContenu("Votre emprunt est en retard");
        n.setDate(LocalDate.now());
        n.setStatut(Notification.Statut.NON_LU);
        notificationRepository.save(n);

        Historique h = new Historique();
        h.setUtilisateur(u);
        h.setType(Historique.Type.EMPRUNT);
        h.setDescription("Emprunt API");
        h.setDateMouvement(LocalDateTime.now());
        h.setEmprunt(e);
        h.setLivre(l);
        h.setReservation(r);
        historiqueRepository.save(h);
    }

    // ─────────────────────────────────────────────────────────────────────
    // Tous les endpoints de liste : 200 + JSON sérialisable (pas de LIE)
    // ─────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Tous les endpoints de liste répondent 200 (DTO sérialisables hors transaction)")
    void tous_les_endpoints_de_liste_repondent_200() throws Exception {
        List<String> urls = List.of(
                "/emprunts",
                "/emprunts/utilisateur/" + utilisateurId,
                "/emprunts/en-retard",
                "/emprunts/recent?size=5",
                "/reservations",
                "/reservations/utilisateur/" + utilisateurId,
                "/amendes",
                "/amendes/utilisateur/" + utilisateurId,
                "/amendes/utilisateur/" + utilisateurId + "/en-attente",
                "/paiements",
                "/paiements/utilisateur/" + utilisateurId,
                "/abonnements",
                "/abonnements/utilisateur/" + utilisateurId,
                "/notifications/utilisateur/" + utilisateurId,
                "/notifications/utilisateur/" + utilisateurId + "/non-lues",
                "/exemplaires",
                "/exemplaires/livre/" + livreRepository.findByActifTrue().get(0).getId(),
                "/livres",
                "/livres/search?titre=Aventure",
                "/livres/page?page=0&size=10",
                "/utilisateurs",
                "/utilisateurs/page?page=0&size=10",
                "/historique",
                "/historique/utilisateur/" + utilisateurId,
                "/statistiques/dashboard");

        for (String url : urls) {
            mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                    .andExpect(status().isOk());
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // Contrat JSON : les clés lues par le frontend sont bien présentes
    // ─────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /emprunts : clés plates attendues par le frontend (dans content)")
    void emprunts_contrat_json() throws Exception {
        mockMvc.perform(get("/emprunts").header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].utilisateurId").exists())
                .andExpect(jsonPath("$.content[0].utilisateurNom").exists())
                .andExpect(jsonPath("$.content[0].livreTitre").exists())
                .andExpect(jsonPath("$.content[0].exemplaireNumero").exists());
    }

    // ─────────────────────────────────────────────────────────────────────
    // P2.3 : contrat de pagination (Spring Data Page → PageResponse Angular)
    // ─────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /emprunts?page=0&size=1 : structure Page complète + LIMIT respecté")
    void emprunts_page_contrat_json() throws Exception {
        mockMvc.perform(get("/emprunts")
                .param("page", "0")
                .param("size", "1")
                .header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                .andExpect(status().isOk())
                // Contenu de la page (LIMIT appliqué côté SQL)
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(1))
                // Métadonnées lues par PageResponse<T> côté Angular
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").exists())
                .andExpect(jsonPath("$.totalPages").exists())
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").exists())
                .andExpect(jsonPath("$.empty").value(false));
    }

    @Test
    @DisplayName("P2.3 : tous les endpoints de liste paginés exposent une Page (content + totalElements)")
    void endpoints_pagines_exposent_une_page() throws Exception {
        List<String> urls = List.of(
                "/emprunts",
                "/emprunts/utilisateur/" + utilisateurId,
                "/emprunts/utilisateur/" + utilisateurId + "/en-cours",
                "/emprunts/en-retard",
                "/reservations",
                "/reservations/utilisateur/" + utilisateurId,
                "/amendes",
                "/amendes/utilisateur/" + utilisateurId,
                "/paiements",
                "/paiements/utilisateur/" + utilisateurId,
                "/abonnements",
                "/abonnements/utilisateur/" + utilisateurId,
                "/notifications/utilisateur/" + utilisateurId,
                "/historique",
                "/exemplaires");

        for (String url : urls) {
            mockMvc.perform(get(url)
                    .param("page", "0")
                    .param("size", "5")
                    .header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray())
                    .andExpect(jsonPath("$.totalElements").exists())
                    .andExpect(jsonPath("$.totalPages").exists())
                    .andExpect(jsonPath("$.number").value(0))
                    .andExpect(jsonPath("$.size").value(5));
        }
    }

    @Test
    @DisplayName("GET /amendes : structure imbriquée amende.emprunt.exemplaire.livre")
    void amendes_contrat_json() throws Exception {
        mockMvc.perform(get("/amendes").header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].emprunt.utilisateur.nom").exists())
                .andExpect(jsonPath("$.content[0].emprunt.exemplaire.numExemplaire").exists())
                .andExpect(jsonPath("$.content[0].emprunt.exemplaire.livre.titre").exists())
                .andExpect(jsonPath("$.content[0].statut").exists());
    }

    @Test
    @DisplayName("GET /abonnements : sous-fiche utilisateur (prenom/nom/identifiant)")
    void abonnements_contrat_json() throws Exception {
        mockMvc.perform(get("/abonnements").header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].utilisateur.nom").exists())
                .andExpect(jsonPath("$.content[0].utilisateur.identifiant").exists());
    }

    @Test
    @DisplayName("GET /paiements : identifiants aplatis abonnementId / amendeId")
    void paiements_contrat_json() throws Exception {
        mockMvc.perform(get("/paiements").header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].amendeId").exists())
                .andExpect(jsonPath("$.content[0].methodePaiement").exists());
    }

    @Test
    @DisplayName("GET /notifications : contenu/type/statut exposés, utilisateur aplati")
    void notifications_contrat_json() throws Exception {
        mockMvc.perform(get("/notifications/utilisateur/" + utilisateurId)
                .header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").exists())
                .andExpect(jsonPath("$.content[0].utilisateurNom").exists());
    }

    @Test
    @DisplayName("GET /historique : identifiants plats (utilisateurId/empruntId/livreId/reservationId)")
    void historique_contrat_json() throws Exception {
        mockMvc.perform(get("/historique").header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].utilisateurId").exists())
                .andExpect(jsonPath("$.content[0].empruntId").exists())
                .andExpect(jsonPath("$.content[0].livreId").exists())
                .andExpect(jsonPath("$.content[0].reservationId").exists());
    }

    @Test
    @DisplayName("GET /exemplaires : livre aplati (livreId/livreTitre)")
    void exemplaires_contrat_json() throws Exception {
        mockMvc.perform(get("/exemplaires").header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].livreId").exists())
                .andExpect(jsonPath("$.content[0].livreTitre").exists());
    }

    @Test
    @DisplayName("GET /utilisateurs : jamais de mot de passe dans le JSON")
    void utilisateurs_sans_mot_de_passe() throws Exception {
        mockMvc.perform(get("/utilisateurs").header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].identifiant").exists())
                .andExpect(jsonPath("$[0].motDePasse").doesNotExist());
    }

    @Test
    @DisplayName("GET /reservations : sous-fiches utilisateur + livre")
    void reservations_contrat_json() throws Exception {
        mockMvc.perform(get("/reservations").header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].utilisateur.nom").exists())
                .andExpect(jsonPath("$.content[0].livre.titre").exists());
    }

    @Test
    @DisplayName("GET /livres : champs du catalogue + compteur d'exemplaires disponibles")
    void livres_contrat_json() throws Exception {
        mockMvc.perform(get("/livres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].titre").exists())
                .andExpect(jsonPath("$[0].auteur").exists())
                .andExpect(jsonPath("$[0].isbn").exists())
                .andExpect(jsonPath("$[0].exemplairesDisponibles").exists());
    }

    @Test
    @DisplayName("GET /livres/page : structure Page stable (content + totalElements)")
    void livres_page_contrat_json() throws Exception {
        mockMvc.perform(get("/livres/page?page=0&size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").exists());
    }

    @Test
    @DisplayName("GET /statistiques/dashboard : DTO complet")
    void statistiques_contrat_json() throws Exception {
        mockMvc.perform(get("/statistiques/dashboard")
                .header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalLivres").exists())
                .andExpect(jsonPath("$.exemplairesDisponibles").exists())
                .andExpect(jsonPath("$.empruntsParMois").isArray())
                .andExpect(jsonPath("$.topLivres").isArray());
    }

    @Test
    @DisplayName("GET /historique/type/EMPRUNT : filtre enum fonctionnel (plus de 500)")
    void historique_filtre_type_fonctionne() throws Exception {
        mockMvc.perform(get("/historique/type/EMPRUNT")
                .header(HttpHeaders.AUTHORIZATION, tokenBiblio))
                .andExpect(status().isOk());
    }
}
