package com.bibliotheque.bibesta.controller;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.reservation.ReservationResponse;
import com.bibliotheque.bibesta.exception.ResourceNotFoundException;
import com.bibliotheque.bibesta.model.Reservation;
import com.bibliotheque.bibesta.security.SecurityUtils; // ← import ajouté
import com.bibliotheque.bibesta.service.ReservationService;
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
@RequestMapping("/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;
    // Mapper : transforme les entités JPA (avec leurs relations LAZY)
    // en DTOs "à plat" que Jackson peut sérialiser sans planter.
    private final Mapper mapper;

    // GET /api/reservations?page=0&size=20 → page de réservations
    @GetMapping
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<Page<ReservationResponse>> findAll(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(mapper.toPageResponse(
                reservationService.findAll(pageable),
                mapper::toReservationResponse));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<ReservationResponse> findById(@PathVariable Integer id) {
        return reservationService.findById(id)
                .map(mapper::toReservationResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Toutes les réservations d'un utilisateur (paginées)
    // Accessible à l'utilisateur lui-même OU au bibliothécaire
    @GetMapping("/utilisateur/{utilisateurId}")
    public ResponseEntity<Page<ReservationResponse>> findByUtilisateur(
            @PathVariable Integer utilisateurId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        SecurityUtils.verifierAccesPropriete(utilisateurId); // ← ajouté
        return ResponseEntity.ok(mapper.toPageResponse(
                reservationService.findByUtilisateurId(utilisateurId, pageable),
                mapper::toReservationResponse));
    }

    // Réservations en attente d'un utilisateur (paginées)
    @GetMapping("/utilisateur/{utilisateurId}/en-attente")
    public ResponseEntity<Page<ReservationResponse>> findEnAttente(
            @PathVariable Integer utilisateurId,
            @PageableDefault(size = 20, sort = "dateReservation", direction = Sort.Direction.ASC) Pageable pageable) {
        SecurityUtils.verifierAccesPropriete(utilisateurId); // ← ajouté
        return ResponseEntity.ok(mapper.toPageResponse(
                reservationService.findEnAttenteByUtilisateurId(utilisateurId, pageable),
                mapper::toReservationResponse));
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> creerReservation(
            @RequestParam Integer utilisateurId,
            @RequestParam Integer livreId) {
        // Un lecteur ne peut réserver que pour lui-même
        SecurityUtils.verifierAccesPropriete(utilisateurId);
        Reservation reservation = reservationService
                .creerReservation(utilisateurId, livreId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toReservationResponse(reservation));
    }

    @PutMapping("/{id}/annuler")
    public ResponseEntity<ReservationResponse> annuler(@PathVariable Integer id) {
        // Retrouve la réservation et vérifie que l'utilisateur peut y accéder
        Reservation reservation = reservationService.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Réservation non trouvée"));
        SecurityUtils.verifierAccesPropriete(reservation.getUtilisateur().getId());
        Reservation updated = reservationService.annuler(id);
        return ResponseEntity.ok(mapper.toReservationResponse(updated));
    }

    @PutMapping("/confirmer/{livreId}")
    @PreAuthorize("hasRole('BIBLIOTHECAIRE')")
    public ResponseEntity<String> confirmer(@PathVariable Integer livreId) {
        reservationService.confirmerReservationsSiDisponible(livreId);
        return ResponseEntity.ok("Réservations vérifiées et confirmées");
    }
}