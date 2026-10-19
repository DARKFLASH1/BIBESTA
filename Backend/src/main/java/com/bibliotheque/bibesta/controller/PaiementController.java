package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.paiement.PaiementResponse;
import com.bibliotheque.bibesta.model.Paiement;
import com.bibliotheque.bibesta.security.SecurityUtils;
import com.bibliotheque.bibesta.service.PaiementService;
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
@RequestMapping("/paiements")
@RequiredArgsConstructor
public class PaiementController {

    private final PaiementService paiementService;
    private final Mapper mapper;

    // GET /api/paiements?page=0&size=20 → page de paiements
    @GetMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Page<PaiementResponse>> findAll(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(mapper.toPageResponse(
                paiementService.findAll(pageable),
                mapper::toPaiementResponse));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<PaiementResponse> findById(@PathVariable Integer id) {
        return paiementService.findById(id)
                .map(mapper::toPaiementResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Paiements d'un utilisateur (paginés)
    // Accessible à l'utilisateur lui-même OU au bibliothécaire
    @GetMapping("/utilisateur/{utilisateurId}")
    public ResponseEntity<Page<PaiementResponse>> findByUtilisateur(
            @PathVariable Integer utilisateurId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        return ResponseEntity.ok(mapper.toPageResponse(
                paiementService.findByUtilisateurId(utilisateurId, pageable),
                mapper::toPaiementResponse));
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
