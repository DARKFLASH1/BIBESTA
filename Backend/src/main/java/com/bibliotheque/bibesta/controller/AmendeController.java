package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.amende.AmendeResponse;
import com.bibliotheque.bibesta.model.Amende;
import com.bibliotheque.bibesta.security.SecurityUtils;
import com.bibliotheque.bibesta.service.AmendeService;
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
@RequestMapping("/amendes")
@RequiredArgsConstructor
public class AmendeController {

    private final AmendeService amendeService;
    private final Mapper mapper;

    // GET /api/amendes?page=0&size=20 → page d'amendes
    @GetMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Page<AmendeResponse>> findAll(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(mapper.toPageResponse(
                amendeService.findAll(pageable),
                mapper::toAmendeResponse));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<AmendeResponse> findById(@PathVariable Integer id) {
        return amendeService.findById(id)
                .map(mapper::toAmendeResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Amendes d'un utilisateur (paginées)
    // Accessible à l'utilisateur lui-même OU au bibliothécaire
    @GetMapping("/utilisateur/{utilisateurId}")
    public ResponseEntity<Page<AmendeResponse>> findByUtilisateur(
            @PathVariable Integer utilisateurId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        return ResponseEntity.ok(mapper.toPageResponse(
                amendeService.findByUtilisateurId(utilisateurId, pageable),
                mapper::toAmendeResponse));
    }

    // Amendes non payées d'un utilisateur (paginées)
    @GetMapping("/utilisateur/{utilisateurId}/en-attente")
    public ResponseEntity<Page<AmendeResponse>> findEnAttente(
            @PathVariable Integer utilisateurId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        return ResponseEntity.ok(mapper.toPageResponse(
                amendeService.findEnAttenteByUtilisateurId(utilisateurId, pageable),
                mapper::toAmendeResponse));
    }

    @PostMapping("/emprunt/{empruntId}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<AmendeResponse> creerAmende(@PathVariable Integer empruntId) {
        Amende amende = amendeService.creerAmende(empruntId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toAmendeResponse(amende));
    }

    @PatchMapping("/{id}/payee")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<AmendeResponse> marquerPayee(@PathVariable Integer id) {
        return ResponseEntity.ok(
                mapper.toAmendeResponse(amendeService.marquerPayee(id)));
    }

    @PatchMapping("/{id}/annuler")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<AmendeResponse> annuler(@PathVariable Integer id) {
        return ResponseEntity.ok(
                mapper.toAmendeResponse(amendeService.annuler(id)));
    }
}
