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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/abonnements")
@RequiredArgsConstructor
public class AbonnementController {

    private final AbonnementService abonnementService;
    private final Mapper mapper;

    // GET /api/abonnements?page=0&size=20 → page d'abonnements
    @GetMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Page<AbonnementResponse>> findAll(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(mapper.toPageResponse(
                abonnementService.findAll(pageable),
                mapper::toAbonnementResponse));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<AbonnementResponse> findById(@PathVariable Integer id) {
        return abonnementService.findById(id)
                .map(mapper::toAbonnementResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Abonnements d'un utilisateur (paginés)
    // Accessible à l'utilisateur lui-même OU au bibliothécaire
    @GetMapping("/utilisateur/{utilisateurId}")
    public ResponseEntity<Page<AbonnementResponse>> findByUtilisateur(
            @PathVariable Integer utilisateurId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        return ResponseEntity.ok(mapper.toPageResponse(
                abonnementService.findByUtilisateurId(utilisateurId, pageable),
                mapper::toAbonnementResponse));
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
