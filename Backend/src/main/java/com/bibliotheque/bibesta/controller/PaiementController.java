package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.paiement.PaiementResponse;
import com.bibliotheque.bibesta.model.Paiement;
import com.bibliotheque.bibesta.security.SecurityUtils;
import com.bibliotheque.bibesta.service.PaiementService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/paiements")
@RequiredArgsConstructor
public class PaiementController {

    private final PaiementService paiementService;
    private final Mapper mapper;

    @GetMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<List<PaiementResponse>> findAll() {
        List<PaiementResponse> reponses = paiementService.findAll()
                .stream()
                .map(mapper::toPaiementResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<PaiementResponse> findById(@PathVariable Integer id) {
        return paiementService.findById(id)
                .map(mapper::toPaiementResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Paiements d'un utilisateur
    // Accessible à l'utilisateur lui-même OU au bibliothécaire
    @GetMapping("/utilisateur/{utilisateurId}")
    public ResponseEntity<List<PaiementResponse>> findByUtilisateur(
            @PathVariable Integer utilisateurId) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        List<PaiementResponse> reponses = paiementService
                .findByUtilisateurId(utilisateurId)
                .stream()
                .map(mapper::toPaiementResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }

    @PostMapping("/abonnement/{abonnementId}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<PaiementResponse> payerAbonnement(
            @PathVariable Integer abonnementId,
            @RequestParam String methodePaiement) {
        Paiement paiement = paiementService
                .payerAbonnement(abonnementId, methodePaiement);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toPaiementResponse(paiement));
    }

    @PostMapping("/amende/{amendeId}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<PaiementResponse> payerAmende(
            @PathVariable Integer amendeId,
            @RequestParam String methodePaiement) {
        Paiement paiement = paiementService
                .payerAmende(amendeId, methodePaiement);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toPaiementResponse(paiement));
    }

    @PatchMapping("/{id}/annuler")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<PaiementResponse> annuler(@PathVariable Integer id) {
        return ResponseEntity.ok(
                mapper.toPaiementResponse(paiementService.annuler(id)));
    }
}
