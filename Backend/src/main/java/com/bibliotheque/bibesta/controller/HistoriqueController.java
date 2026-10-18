package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.historique.HistoriqueResponse;
import com.bibliotheque.bibesta.service.HistoriqueService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/historique")
@RequiredArgsConstructor
public class HistoriqueController {

    private final HistoriqueService historiqueService;
    private final Mapper mapper;

    // GET /api/historique → tout l'historique
    // Réservé au bibliothécaire
    @GetMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<List<HistoriqueResponse>> findAll() {
        List<HistoriqueResponse> reponses = historiqueService.findAll()
                .stream()
                .map(mapper::toHistoriqueResponse)
                .toList();
        return ResponseEntity.ok(reponses);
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

    // GET /api/historique/utilisateur/2
    // Historique complet d'un utilisateur
    @GetMapping("/utilisateur/{utilisateurId}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<List<HistoriqueResponse>> findByUtilisateur(
            @PathVariable Integer utilisateurId) {
        List<HistoriqueResponse> reponses = historiqueService
                .findByUtilisateurId(utilisateurId)
                .stream()
                .map(mapper::toHistoriqueResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }

    // GET /api/historique/livre/1
    // Historique d'un livre
    @GetMapping("/livre/{livreId}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<List<HistoriqueResponse>> findByLivre(
            @PathVariable Integer livreId) {
        List<HistoriqueResponse> reponses = historiqueService
                .findByLivreId(livreId)
                .stream()
                .map(mapper::toHistoriqueResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }

    // GET /api/historique/type/EMPRUNT
    // Historique par type d'action
    @GetMapping("/type/{type}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<List<HistoriqueResponse>> findByType(
            @PathVariable String type) {
        List<HistoriqueResponse> reponses = historiqueService
                .findByType(type)
                .stream()
                .map(mapper::toHistoriqueResponse)
                .toList();
        return ResponseEntity.ok(reponses);
    }
}
