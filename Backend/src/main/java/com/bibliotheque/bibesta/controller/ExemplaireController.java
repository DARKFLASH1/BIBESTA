package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.exemplaire.ExemplaireRequest;
import com.bibliotheque.bibesta.dto.exemplaire.ExemplaireResponse;
import com.bibliotheque.bibesta.model.Exemplaire;
import com.bibliotheque.bibesta.model.Exemplaire.StatutDisponibilite;
import com.bibliotheque.bibesta.service.ExemplaireService;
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
import java.util.List;

@RestController
@RequestMapping("/exemplaires")
@RequiredArgsConstructor
public class ExemplaireController {

    private final ExemplaireService exemplaireService;
    private final Mapper mapper;

    // GET /api/exemplaires?page=0&size=20 → page d'exemplaires
    @GetMapping
    public ResponseEntity<Page<ExemplaireResponse>> findAll(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(mapper.toPageResponse(
                exemplaireService.findAll(pageable),
                mapper::toExemplaireResponse));
    }

    // GET /api/exemplaires/1 → un exemplaire par id
    @GetMapping("/{id}")
    public ResponseEntity<ExemplaireResponse> findById(@PathVariable Integer id) {
        return exemplaireService.findById(id)
                .map(mapper::toExemplaireResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // GET /api/exemplaires/livre/1?page=0&size=20 → page des exemplaires d'un livre
    @GetMapping("/livre/{livreId}")
    public ResponseEntity<Page<ExemplaireResponse>> findByLivreId(
            @PathVariable Integer livreId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(mapper.toPageResponse(
                exemplaireService.findByLivreId(livreId, pageable),
                mapper::toExemplaireResponse));
    }

    // GET /api/exemplaires/livre/1/disponibles → exemplaires disponibles d'un livre
    // (VOLONTAIREMENT NON PAGINÉ : liste bornée par le nombre d'exemplaires d'un
    // livre, consommée par le sélecteur de la page « emprunts » qui doit
    // afficher toutes les copies disponibles d'un coup.)
    @GetMapping("/livre/{livreId}/disponibles")
    public ResponseEntity<List<ExemplaireResponse>> findDisponibles(
            @PathVariable Integer livreId) {
        List<ExemplaireResponse> reponses = exemplaireService
                .findDisponiblesByLivreId(livreId)
                .stream()
                .map(mapper::toExemplaireResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }

    // POST /api/exemplaires/livre/1 → crée un exemplaire pour le livre 1
    @PostMapping("/livre/{livreId}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<ExemplaireResponse> save(
            @PathVariable Integer livreId,
            @Valid @RequestBody ExemplaireRequest request) {
        Exemplaire saved = exemplaireService.save(
                livreId, mapper.toExemplaireEntity(request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toExemplaireResponse(saved));
    }

    // PATCH /api/exemplaires/1/etat?nouvelEtat=EMPRUNTE → change la disponibilité
    @PatchMapping("/{id}/etat")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    // @PatchMapping = modification partielle (juste l'état, pas tout l'objet)
    public ResponseEntity<ExemplaireResponse> updateEtat(
            @PathVariable Integer id,
            @RequestParam StatutDisponibilite nouvelEtat) {
        return ResponseEntity.ok(
                mapper.toExemplaireResponse(
                        exemplaireService.updateEtat(id, nouvelEtat)));
    }

    // DELETE /api/exemplaires/1 → supprime un exemplaire
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Void> deleteById(@PathVariable Integer id) {
        exemplaireService.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
