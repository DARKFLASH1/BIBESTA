package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.historique.HistoriqueResponse;
import com.bibliotheque.bibesta.service.HistoriqueService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/historique")
@RequiredArgsConstructor
public class HistoriqueController {

    private final HistoriqueService historiqueService;
    private final Mapper mapper;

    // GET /api/historique?page=0&size=20 → page d'historique
    // Réservé au bibliothécaire
    @GetMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Page<HistoriqueResponse>> findAll(
            @PageableDefault(size = 20, sort = "dateMouvement", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(mapper.toPageResponse(
                historiqueService.findAll(pageable),
                mapper::toHistoriqueResponse));
    }

    // GET /api/historique/1 → un historique par id
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<HistoriqueResponse> findById(@PathVariable Integer id) {
        return historiqueService.findById(id)
                .map(mapper::toHistoriqueResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // GET /api/historique/utilisateur/2?page=0&size=20
    // Historique complet d'un utilisateur (paginé)
    @GetMapping("/utilisateur/{utilisateurId}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Page<HistoriqueResponse>> findByUtilisateur(
            @PathVariable Integer utilisateurId,
            @PageableDefault(size = 20, sort = "dateMouvement", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(mapper.toPageResponse(
                historiqueService.findByUtilisateurId(utilisateurId, pageable),
                mapper::toHistoriqueResponse));
    }

    // GET /api/historique/livre/1?page=0&size=20
    // Historique d'un livre (paginé)
    @GetMapping("/livre/{livreId}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Page<HistoriqueResponse>> findByLivre(
            @PathVariable Integer livreId,
            @PageableDefault(size = 20, sort = "dateMouvement", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(mapper.toPageResponse(
                historiqueService.findByLivreId(livreId, pageable),
                mapper::toHistoriqueResponse));
    }

    // GET /api/historique/type/EMPRUNT?page=0&size=20
    // Historique par type d'action (paginé)
    @GetMapping("/type/{type}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Page<HistoriqueResponse>> findByType(
            @PathVariable String type,
            @PageableDefault(size = 20, sort = "dateMouvement", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(mapper.toPageResponse(
                historiqueService.findByType(type, pageable),
                mapper::toHistoriqueResponse));
    }
}
