package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.abonnement.AbonnementRequest;
import com.bibliotheque.bibesta.dto.abonnement.AbonnementResponse;
import com.bibliotheque.bibesta.model.Abonnement;
import com.bibliotheque.bibesta.model.Abonnement.StatutPaiement;
import com.bibliotheque.bibesta.security.SecurityUtils;
import com.bibliotheque.bibesta.service.AbonnementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/abonnements")
@RequiredArgsConstructor
public class AbonnementController {

    private final AbonnementService abonnementService;
    private final Mapper mapper;

    @GetMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<List<AbonnementResponse>> findAll() {
        List<AbonnementResponse> reponses = abonnementService.findAll()
                .stream()
                .map(mapper::toAbonnementResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<AbonnementResponse> findById(@PathVariable Integer id) {
        return abonnementService.findById(id)
                .map(mapper::toAbonnementResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Abonnements d'un utilisateur
    // Accessible à l'utilisateur lui-même OU au bibliothécaire
    @GetMapping("/utilisateur/{utilisateurId}")
    public ResponseEntity<List<AbonnementResponse>> findByUtilisateur(
            @PathVariable Integer utilisateurId) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        List<AbonnementResponse> reponses = abonnementService
                .findByUtilisateurId(utilisateurId)
                .stream()
                .map(mapper::toAbonnementResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }

    // Vérifie si un utilisateur a un abonnement actif
    @GetMapping("/utilisateur/{utilisateurId}/actif")
    public ResponseEntity<Boolean> hasAbonnementActif(
            @PathVariable Integer utilisateurId) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        return ResponseEntity.ok(
                abonnementService.hasAbonnementActif(utilisateurId));
    }

    @PostMapping("/utilisateur/{utilisateurId}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<AbonnementResponse> save(
            @PathVariable Integer utilisateurId,
            @Valid @RequestBody AbonnementRequest request) {
        Abonnement saved = abonnementService.save(
                utilisateurId, mapper.toAbonnementEntity(request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toAbonnementResponse(saved));
    }

    @PatchMapping("/{id}/statut")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<AbonnementResponse> updateStatut(
            @PathVariable Integer id,
            @RequestParam StatutPaiement nouveauStatut) {
        return ResponseEntity.ok(
                mapper.toAbonnementResponse(
                        abonnementService.updateStatut(id, nouveauStatut)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Void> deleteById(@PathVariable Integer id) {
        abonnementService.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
