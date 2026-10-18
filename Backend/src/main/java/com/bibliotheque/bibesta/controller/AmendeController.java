package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.amende.AmendeResponse;
import com.bibliotheque.bibesta.model.Amende;
import com.bibliotheque.bibesta.security.SecurityUtils;
import com.bibliotheque.bibesta.service.AmendeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/amendes")
@RequiredArgsConstructor
public class AmendeController {

    private final AmendeService amendeService;
    private final Mapper mapper;

    @GetMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<List<AmendeResponse>> findAll() {
        List<AmendeResponse> reponses = amendeService.findAll()
                .stream()
                .map(mapper::toAmendeResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<AmendeResponse> findById(@PathVariable Integer id) {
        return amendeService.findById(id)
                .map(mapper::toAmendeResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Amendes d'un utilisateur
    // Accessible à l'utilisateur lui-même OU au bibliothécaire
    @GetMapping("/utilisateur/{utilisateurId}")
    public ResponseEntity<List<AmendeResponse>> findByUtilisateur(
            @PathVariable Integer utilisateurId) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        List<AmendeResponse> reponses = amendeService
                .findByUtilisateurId(utilisateurId)
                .stream()
                .map(mapper::toAmendeResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }

    // Amendes non payées d'un utilisateur
    @GetMapping("/utilisateur/{utilisateurId}/en-attente")
    public ResponseEntity<List<AmendeResponse>> findEnAttente(
            @PathVariable Integer utilisateurId) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        List<AmendeResponse> reponses = amendeService
                .findEnAttenteByUtilisateurId(utilisateurId)
                .stream()
                .map(mapper::toAmendeResponse)
                .toList();
        return ResponseEntity.ok(reponses);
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
