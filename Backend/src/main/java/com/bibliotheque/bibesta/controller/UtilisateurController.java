package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.utilisateur.UtilisateurRequest;
import com.bibliotheque.bibesta.dto.utilisateur.UtilisateurResponse;
import com.bibliotheque.bibesta.model.Utilisateur;
import com.bibliotheque.bibesta.service.UtilisateurService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/utilisateurs")
@RequiredArgsConstructor
public class UtilisateurController {

    private final UtilisateurService utilisateurService;
    private final Mapper mapper;

    // GET /utilisateurs/page?page=0&size=10
    // Liste paginée des utilisateurs — bibliothécaire uniquement
    @GetMapping("/page")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Page<UtilisateurResponse>> findAllPagines(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("nom").ascending());
        Page<UtilisateurResponse> reponses = utilisateurService
                .findAllPagines(pageable)
                .map(mapper::toUtilisateurResponse);
        return ResponseEntity.ok(reponses);
    }

    // Endpoints existants conservés
    @GetMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<List<UtilisateurResponse>> findAll() {
        List<UtilisateurResponse> reponses = utilisateurService.findAll()
                .stream()
                .map(mapper::toUtilisateurResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<UtilisateurResponse> findById(@PathVariable Integer id) {
        return utilisateurService.findById(id)
                .map(mapper::toUtilisateurResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<UtilisateurResponse> save(
            @Valid @RequestBody UtilisateurRequest request) {
        Utilisateur saved = utilisateurService.save(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toUtilisateurResponse(saved));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<UtilisateurResponse> update(
            @PathVariable Integer id,
            @Valid @RequestBody UtilisateurRequest request) {
        return ResponseEntity.ok(
                mapper.toUtilisateurResponse(utilisateurService.update(id, request)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Void> deleteById(@PathVariable Integer id) {
        utilisateurService.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
