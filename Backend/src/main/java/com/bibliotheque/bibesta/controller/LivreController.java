package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.livre.LivreRequest;
import com.bibliotheque.bibesta.dto.livre.LivreResponse;
import com.bibliotheque.bibesta.model.Livre;
import com.bibliotheque.bibesta.service.LivreService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/livres")
@RequiredArgsConstructor
public class LivreController {

    private final LivreService livreService;
    private final Mapper mapper;

    // ─────────────────────────────────────────
    // ENDPOINTS PAGINÉS (nouveaux — à utiliser côté Angular)
    // ─────────────────────────────────────────

    // GET /livres/page?page=0&size=10&sort=titre
    // Retourne une page de livres avec les infos de pagination
    // Exemple de réponse : { content: [...], totalPages: 5, totalElements: 48 }
    @GetMapping("/page")
    public ResponseEntity<Page<LivreResponse>> getAllLivresPagines(
            // @RequestParam(defaultValue = "0") = si le paramètre est absent, on prend 0
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "titre") String sort) {

        // PageRequest.of = crée l'objet Pageable avec page + taille + tri
        Pageable pageable = PageRequest.of(page, size, Sort.by(sort).ascending());
        return ResponseEntity.ok(toPageReponses(livreService.getAllLivresPagines(pageable)));
    }

    // GET /livres/search/page?query=java&page=0&size=10
    // Recherche paginée dans titre, auteur et catégorie
    @GetMapping("/search/page")
    public ResponseEntity<Page<LivreResponse>> searchLivresPagines(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("titre").ascending());
        return ResponseEntity.ok(
                toPageReponses(livreService.searchLivresPagines(query, pageable)));
    }

    // ─────────────────────────────────────────
    // ENDPOINTS EXISTANTS (conservés pour compatibilité)
    // ─────────────────────────────────────────

    @GetMapping
    public ResponseEntity<List<LivreResponse>> getAllLivres() {
        return ResponseEntity.ok(toReponses(livreService.getAllLivres()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<LivreResponse> getLivreById(@PathVariable Integer id) {
        Optional<Livre> livre = livreService.getLivreById(id);
        if (livre.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Map<Integer, Long> dispo = livreService
                .compterExemplairesDisponiblesParLivre(List.of(id));
        return ResponseEntity.ok(mapper.toLivreResponse(
                livre.get(), dispo.getOrDefault(id, 0L)));
    }

    @PostMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<LivreResponse> createLivre(
            @Valid @RequestBody LivreRequest request) {
        // Le DTO de requête n'expose ni l'id ni le drapeau « actif » :
        // impossible pour un client de les forcer.
        Livre saved = livreService.saveLivre(mapper.toLivreEntity(request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toLivreResponse(saved, 0L));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<LivreResponse> updateLivre(
            @PathVariable Integer id,
            @Valid @RequestBody LivreRequest request) {
        Livre updated = livreService.updateLivre(id, mapper.toLivreEntity(request));
        Map<Integer, Long> dispo = livreService
                .compterExemplairesDisponiblesParLivre(List.of(updated.getId()));
        return ResponseEntity.ok(mapper.toLivreResponse(
                updated, dispo.getOrDefault(updated.getId(), 0L)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Void> deleteLivre(@PathVariable Integer id) {
        livreService.deleteLivre(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/search")
    public ResponseEntity<List<LivreResponse>> searchLivres(
            @RequestParam(required = false) String titre,
            @RequestParam(required = false) String auteur,
            @RequestParam(required = false) String isbn,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String langue,
            @RequestParam(required = false) String categorie) {
        List<Livre> livres = livreService.searchLivres(
                titre, auteur, isbn, genre, langue, categorie);
        return ResponseEntity.ok(toReponses(livres));
    }

    // ─────────────────────────────────────────
    // Helpers internes : entités → DTOs
    // Le comptage des exemplaires disponibles est groupé (1 requête pour les
    // livres affichés) afin de ne pas créer de N+1.
    // ─────────────────────────────────────────

    private List<LivreResponse> toReponses(List<Livre> livres) {
        Map<Integer, Long> dispo = livreService
                .compterExemplairesDisponiblesParLivre(
                        livres.stream().map(Livre::getId).toList());
        return livres.stream()
                .map(livre -> mapper.toLivreResponse(
                        livre, dispo.getOrDefault(livre.getId(), 0L)))
                .toList();
    }

    private Page<LivreResponse> toPageReponses(Page<Livre> page) {
        Map<Integer, Long> dispo = livreService
                .compterExemplairesDisponiblesParLivre(
                        page.getContent().stream().map(Livre::getId).toList());
        return page.map(livre -> mapper.toLivreResponse(
                livre, dispo.getOrDefault(livre.getId(), 0L)));
    }
}
