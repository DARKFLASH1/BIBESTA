package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.model.Emprunt;
import com.bibliotheque.bibesta.service.EmpruntService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.emprunt.EmpruntResponse;
import com.bibliotheque.bibesta.dto.emprunt.EmpruntRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import com.bibliotheque.bibesta.security.SecurityUtils;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/emprunts")
@RequiredArgsConstructor
public class EmpruntController {
    private final Mapper mapper;
    private final EmpruntService empruntService;

    // GET /api/emprunts?page=0&size=20&sort=id,desc → page d'emprunts
    //
    // P2.3 : retour Pageable/Page. Sans tri explicite, l'ordre SQL n'est pas
    // garanti : un tri par défaut (id décroissant = plus récents d'abord) est
    // appliqué pour éviter doublons/omissions entre deux pages.
    @GetMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Page<EmpruntResponse>> findAll(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(mapper.toPageResponse(
                empruntService.findAll(pageable),
                mapper::toEmpruntResponse));
    }

    // GET /api/emprunts/1 → un emprunt par id
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<EmpruntResponse> findById(@PathVariable Integer id) {
        return empruntService.findById(id)
                .map(mapper::toEmpruntResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // GET /api/emprunts/utilisateur/2?page=0&size=20 → page des emprunts d'un utilisateur
    @GetMapping("/utilisateur/{utilisateurId}")
    public ResponseEntity<Page<EmpruntResponse>> findByUtilisateur(
            @PathVariable Integer utilisateurId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        return ResponseEntity.ok(mapper.toPageResponse(
                empruntService.findByUtilisateurId(utilisateurId, pageable),
                mapper::toEmpruntResponse));
    }

    // GET /api/emprunts/utilisateur/2/en-cours?page=0&size=20
    // Emprunts en cours d'un utilisateur (paginés)
    @GetMapping("/utilisateur/{utilisateurId}/en-cours")
    public ResponseEntity<Page<EmpruntResponse>> findEnCours(
            @PathVariable Integer utilisateurId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        return ResponseEntity.ok(mapper.toPageResponse(
                empruntService.findEnCoursByUtilisateurId(utilisateurId, pageable),
                mapper::toEmpruntResponse));
    }

    // GET /api/emprunts/en-retard?page=0&size=20 → page des emprunts en retard
    // Réservé au bibliothécaire
    @GetMapping("/en-retard")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Page<EmpruntResponse>> findEnRetard(
            @PageableDefault(size = 20, sort = "dateRetourPrevue", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(mapper.toPageResponse(
                empruntService.findEnRetard(pageable),
                mapper::toEmpruntResponse));
    }

    // GET /api/emprunts/recent?size=5 → les derniers emprunts
    // Réservé au bibliothécaire
    @GetMapping("/recent")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<List<EmpruntResponse>> findRecent(
            @RequestParam(defaultValue = "5") int size) {
        List<Emprunt> emprunts = empruntService.findRecent(size);
        List<EmpruntResponse> responses = emprunts.stream()
                .map(mapper::toEmpruntResponse)
                .toList();
        return ResponseEntity.ok(responses);
    }

    // POST /api/emprunts?utilisateurId=2&exemplaireId=1
    // Crée un nouvel emprunt
    @PostMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<EmpruntResponse> creerEmprunt(
            @Valid @RequestBody EmpruntRequest request) {
        Emprunt emprunt = empruntService.creerEmprunt(
                request.utilisateurId(),
                request.exemplaireId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toEmpruntResponse(emprunt));
    }

    // PUT /api/emprunts/1/retour → enregistre le retour d'un livre
    @PutMapping("/{id}/retour")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<EmpruntResponse> enregistrerRetour(@PathVariable Integer id) {
        return ResponseEntity.ok(mapper.toEmpruntResponse(empruntService.enregistrerRetour(id)));
    }

    // PUT /api/emprunts/retards/update
    // Met à jour tous les emprunts en retard
    @PutMapping("/retards/update")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<String> mettreAJourRetards() {
        empruntService.mettreAJourRetards();
        return ResponseEntity.ok("Retards mis à jour avec succès");
    }
}