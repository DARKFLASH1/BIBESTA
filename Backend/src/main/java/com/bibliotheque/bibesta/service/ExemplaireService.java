package com.bibliotheque.bibesta.service;

import com.bibliotheque.bibesta.exception.BusinessException;
import com.bibliotheque.bibesta.exception.ResourceNotFoundException;
import com.bibliotheque.bibesta.model.Exemplaire;
import com.bibliotheque.bibesta.model.Exemplaire.StatutDisponibilite;
import com.bibliotheque.bibesta.model.Livre;
import com.bibliotheque.bibesta.repository.ExemplaireRepository;
import com.bibliotheque.bibesta.repository.LivreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ExemplaireService {

    private final ExemplaireRepository exemplaireRepository;
    private final LivreRepository livreRepository;
    // On a besoin de LivreRepository pour vérifier que le livre existe

    // Retourne une PAGE de tous les exemplaires (GET /exemplaires).
    public Page<Exemplaire> findAll(Pageable pageable) {
        return exemplaireRepository.findAll(pageable);
    }

    // Retourne un exemplaire par son id
    public Optional<Exemplaire> findById(Integer id) {
        return exemplaireRepository.findById(id);
    }

    // Retourne une PAGE des exemplaires d'un livre (GET /exemplaires/livre/{id}).
    public Page<Exemplaire> findByLivreId(Integer livreId, Pageable pageable) {
        return exemplaireRepository.findByLivreId(livreId, pageable);
    }

    // Retourne les exemplaires disponibles d'un livre
    public List<Exemplaire> findDisponiblesByLivreId(Integer livreId) {
        return exemplaireRepository.findByLivreIdAndStatutDisponibilite(
                livreId, StatutDisponibilite.DISPONIBLE);
    }

    // Vérifie si un livre a au moins un exemplaire disponible
    public boolean hasExemplaireDisponible(Integer livreId) {
        return exemplaireRepository.countByLivreIdAndStatutDisponibilite(
                livreId, StatutDisponibilite.DISPONIBLE) > 0;
    }

    // Crée un nouvel exemplaire pour un livre
    public Exemplaire save(Integer livreId, Exemplaire exemplaire) {

        // Vérifie que le livre existe
        Livre livre = livreRepository.findById(livreId)
                .orElseThrow(() -> new ResourceNotFoundException("Livre non trouvé avec l'id : " + livreId));

        // Associe l'exemplaire au livre
        exemplaire.setLivre(livre);

        // Par défaut, un nouvel exemplaire est DISPONIBLE
        if (exemplaire.getStatutDisponibilite() == null) {
            exemplaire.setStatutDisponibilite(StatutDisponibilite.DISPONIBLE);
        }

        return exemplaireRepository.save(exemplaire);
    }

    // Change la disponibilité d'un exemplaire (DISPONIBLE, EMPRUNTE, etc.)
    public Exemplaire updateEtat(Integer id, StatutDisponibilite nouvelEtat) {

        Exemplaire exemplaire = exemplaireRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Exemplaire non trouvé"));

        exemplaire.setStatutDisponibilite(nouvelEtat);
        return exemplaireRepository.save(exemplaire);
    }

    // Supprime un exemplaire
    public void deleteById(Integer id) {

        Exemplaire exemplaire = exemplaireRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Exemplaire non trouvé"));

        // On ne peut pas supprimer un exemplaire emprunté
        if (exemplaire.getStatutDisponibilite() == StatutDisponibilite.EMPRUNTE) {
            throw new BusinessException("Impossible de supprimer un exemplaire emprunté");
        }

        exemplaireRepository.deleteById(id);
    }
}