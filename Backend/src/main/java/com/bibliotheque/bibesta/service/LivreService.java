package com.bibliotheque.bibesta.service;

import com.bibliotheque.bibesta.exception.BusinessException;
import com.bibliotheque.bibesta.exception.ResourceNotFoundException;
import com.bibliotheque.bibesta.model.Emprunt.Statut;
import com.bibliotheque.bibesta.model.Exemplaire.StatutDisponibilite;
import com.bibliotheque.bibesta.model.Livre;
import com.bibliotheque.bibesta.repository.EmpruntRepository;
import com.bibliotheque.bibesta.repository.ExemplaireRepository;
import com.bibliotheque.bibesta.repository.LivreRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
public class LivreService {

    private final LivreRepository livreRepository;
    private final EmpruntRepository empruntRepository;
    private final ExemplaireRepository exemplaireRepository;

    @Autowired
    public LivreService(LivreRepository livreRepository,
            EmpruntRepository empruntRepository,
            ExemplaireRepository exemplaireRepository) {
        this.livreRepository = livreRepository;
        this.empruntRepository = empruntRepository;
        this.exemplaireRepository = exemplaireRepository;
    }

    /**
     * Nombre d'exemplaires DISPONIBLES pour les livres demandés, en une seule
     * requête agrégée (évite le N+1 quand les contrôleurs construisent les
     * LivreResponse).
     *
     * @param livreIds identifiants des livres à compter (généralement ceux de la
     *                 page courante)
     * @return map livreId → nombre d'exemplaires disponibles (livres absents = 0)
     */
    public Map<Integer, Long> compterExemplairesDisponiblesParLivre(
            Collection<Integer> livreIds) {
        if (livreIds == null || livreIds.isEmpty()) {
            return Map.of();
        }
        return exemplaireRepository
                .countDisponiblesParLivreIds(livreIds, StatutDisponibilite.DISPONIBLE)
                .stream()
                .collect(Collectors.toMap(
                        ligne -> ((Number) ligne[0]).intValue(),
                        ligne -> ((Number) ligne[1]).longValue(),
                        Long::sum));
    }

    /**
     * Sauvegarde un nouveau livre
     * 
     * @param livre Le livre à sauvegarder
     * @return Le livre sauvegardé
     * @throws IllegalArgumentException si l'ISBN existe déjà
     */
    public Livre saveLivre(Livre livre) {
        if (livre.getActif() == null) {
            livre.setActif(true);
        }
        // Normalise l'ISBN : une chaîne vide venant du formulaire Angular
        // ("") doit être traitée comme "pas d'ISBN fourni", pas comme "ISBN invalide".
        if (livre.getIsbn() != null && livre.getIsbn().isBlank()) {
            livre.setIsbn(null);
        }

        // Valider que l'ISBN est unique (seulement s'il y en a un)
        if (livre.getIsbn() != null && livreRepository.findByIsbn(livre.getIsbn()).isPresent()) {
            throw new BusinessException("Un livre avec cet ISBN existe déjà");
        }

        // Valider le format (seulement s'il y en a un)
        if (livre.getIsbn() != null && !isValidIsbn(livre.getIsbn())) {
            throw new BusinessException("ISBN invalide. Format accepté : 10 ou 13 chiffres.");
        }

        return livreRepository.save(livre);
    }

    // Retourne tous les livres ACTIFS (exclut les désactivés)
    public List<Livre> getAllLivres() {
        return livreRepository.findByActifTrue();
    }

    // Liste paginée — actifs seulement
    public Page<Livre> getAllLivresPagines(Pageable pageable) {
        return livreRepository.findByActifTrue(pageable);
    }

    // Recherche paginée — actifs seulement
    public Page<Livre> searchLivresPagines(String query, Pageable pageable) {
        if (query == null || query.isBlank()) {
            return livreRepository.findByActifTrue(pageable);
        }
        return livreRepository
                .findByActifTrueAndTitreContainingIgnoreCaseOrActifTrueAndAuteurContainingIgnoreCaseOrActifTrueAndCategorieContainingIgnoreCase(
                        query, query, query, pageable);
    }

    // Recherche multicritère — actifs seulement (P2.11)
    public List<Livre> searchLivres(String titre, String auteur, String isbn,
            String genre, String langue, String categorie) {

        String t = normaliser(titre);
        String a = normaliser(auteur);
        String i = normaliser(isbn);
        String g = normaliser(genre);
        String l = normaliser(langue);
        String c = normaliser(categorie);

        // Aucun critère → renvoie tous les livres actifs
        if (t == null && a == null && i == null
                && g == null && l == null && c == null) {
            return getAllLivres();
        }

        // Requête combinée unique : tous les critères fournis sont combinés
        // avec AND (au lieu d'appliquer le seul premier non vide comme avant).
        return livreRepository.searchMulticriteres(t, a, i, g, l, c);
    }

    private String normaliser(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    /**
     * Récupère tous les livres
     * 
     * @return Liste de tous les livres
     */

    /**
     * Récupère un livre par son ID
     * 
     * @param id L'ID du livre
     * @return Le livre trouvé ou Optional vide
     */
    public Optional<Livre> getLivreById(int id) {
        return livreRepository.findById(id);
    }

    /**
     * Supprime un livre par son ID
     * 
     * @param id L'ID du livre à supprimer
     * @throws IllegalArgumentException si le livre n'est pas trouvé
     * @throws RuntimeException         si le livre est emprunté
     */
    public void deleteLivre(int id) {
        Livre livre = livreRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Livre non trouvé avec l'ID : " + id));

        // Vérifier si le livre est emprunté
        if (isLivreEmprunte(livre)) {
            throw new BusinessException("Impossible de supprimer le livre : il est actuellement emprunté");
        }

        // Désactivation logique au lieu d'une suppression physique (RG12)
        // Préserve l'historique des emprunts et évite les erreurs de clé étrangère
        livre.setActif(false);
        livreRepository.save(livre);
    }

    /**
     * Met à jour un livre existant
     * 
     * @param id    L'ID du livre à mettre à jour
     * @param livre Les nouvelles données
     * @return Le livre mis à jour
     * @throws IllegalArgumentException si le livre n'est pas trouvé ou si l'ISBN
     *                                  existe déjà pour un autre livre
     */
    public Livre updateLivre(int id, Livre livre) {

        Livre livreExistant = livreRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Livre non trouvé avec l'ID : " + id));

        if (livre.getActif() == null) {
            livre.setActif(livreExistant.getActif());
        }
        // Même normalisation qu'à la création
        if (livre.getIsbn() != null && livre.getIsbn().isBlank()) {
            livre.setIsbn(null);
        }

        if (livre.getIsbn() != null && !livre.getIsbn().equals(livreExistant.getIsbn())) {
            if (livreRepository.findByIsbn(livre.getIsbn()).isPresent()) {
                throw new BusinessException("Un autre livre avec cet ISBN existe déjà");
            }
            // Valider le format du nouvel ISBN
            if (!isValidIsbn(livre.getIsbn())) {
                throw new BusinessException("ISBN invalide. Format accepté : 10 ou 13 chiffres.");
            }
        }

        // Mettre à jour les champs
        livreExistant.setTitre(livre.getTitre() != null ? livre.getTitre() : livreExistant.getTitre());
        livreExistant.setAuteur(livre.getAuteur() != null ? livre.getAuteur() : livreExistant.getAuteur());
        livreExistant.setEdition(livre.getEdition() != null ? livre.getEdition() : livreExistant.getEdition());
        livreExistant.setIsbn(livre.getIsbn() != null ? livre.getIsbn() : livreExistant.getIsbn());
        livreExistant.setLangue(livre.getLangue() != null ? livre.getLangue() : livreExistant.getLangue());
        livreExistant.setAnneePublication(livre.getAnneePublication() != null ? livre.getAnneePublication()
                : livreExistant.getAnneePublication());
        livreExistant.setNombrePages(livre.getNombrePages() != null ? livre.getNombrePages()
                : livreExistant.getNombrePages());
        livreExistant.setGenre(livre.getGenre() != null ? livre.getGenre() : livreExistant.getGenre());

        return livreRepository.save(livreExistant);
    }

    private boolean isValidIsbn(String isbn) {
        // Supprime tous les tirets et espaces
        String cleaned = isbn.replaceAll("[- ]", "");
        // Un ISBN valide contient 10 ou 13 chiffres uniquement
        return cleaned.matches("\\d{10}|\\d{13}");
    }

    /**
     * Recherche des livres selon plusieurs critères
     * 
     * @param titre  Titre du livre (optionnel)
     * @param auteur Auteur du livre (optionnel)
     * @param isbn   ISBN du livre (optionnel)
     * @param genre  Genre du livre (optionnel)
     * @param langue Langue du livre (optionnel)
     * @return Liste des livres correspondant aux critères
     */

    /**
     * Vérifie si un livre est emprunté
     * 
     * @param livre Le livre à vérifier
     * @return true si le livre est emprunté, false sinon
     */
    private boolean isLivreEmprunte(Livre livre) {
        // Un livre est "emprunté" si au moins un de ses exemplaires a un emprunt
        // au statut EN_COURS.
        // Requête unique SQL (JOIN exemplaire) : remplace l'ancien parcours
        // 1 requête par exemplaire (N+1).
        return empruntRepository.existsByLivreIdAndStatut(livre.getId(), Statut.EN_COURS);
    }

}