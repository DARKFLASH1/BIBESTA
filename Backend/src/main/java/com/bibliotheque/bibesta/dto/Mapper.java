package com.bibliotheque.bibesta.dto;

import com.bibliotheque.bibesta.dto.abonnement.AbonnementRequest;
import com.bibliotheque.bibesta.dto.abonnement.AbonnementResponse;
import com.bibliotheque.bibesta.dto.amende.AmendeResponse;
import com.bibliotheque.bibesta.dto.emprunt.EmpruntResponse;
import com.bibliotheque.bibesta.dto.exemplaire.ExemplaireRequest;
import com.bibliotheque.bibesta.dto.exemplaire.ExemplaireResponse;
import com.bibliotheque.bibesta.dto.historique.HistoriqueResponse;
import com.bibliotheque.bibesta.dto.livre.LivreRequest;
import com.bibliotheque.bibesta.dto.livre.LivreResponse;
import com.bibliotheque.bibesta.dto.notification.NotificationResponse;
import com.bibliotheque.bibesta.dto.paiement.PaiementResponse;
import com.bibliotheque.bibesta.dto.reservation.ReservationResponse;
import com.bibliotheque.bibesta.dto.utilisateur.UtilisateurResponse;
import com.bibliotheque.bibesta.model.Abonnement;
import com.bibliotheque.bibesta.model.Amende;
import com.bibliotheque.bibesta.model.Emprunt;
import com.bibliotheque.bibesta.model.Exemplaire;
import com.bibliotheque.bibesta.model.Historique;
import com.bibliotheque.bibesta.model.Livre;
import com.bibliotheque.bibesta.model.Notification;
import com.bibliotheque.bibesta.model.Paiement;
import com.bibliotheque.bibesta.model.Reservation;
import com.bibliotheque.bibesta.model.Utilisateur;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.util.function.Function;

/**
 * Convertisseur unique entité JPA → DTO (et DTO de requête → entité).
 *
 * <p>
 * Règle : aucune méthode publique de ce Mapper ne retourne d'entité JPA.
 * Les entités ne sortent donc jamais d'un contrôleur, ce qui évite les
 * {@code LazyInitializationException} (spring.jpa.open-in-view=false) et
 * empêche la fuite du mot de passe haché dans le JSON.
 */
@Component // Spring gère cet objet
public class Mapper {

    // ─────────────────────────────────────────────────────────────────────
    // Utilisateur
    // ─────────────────────────────────────────────────────────────────────

    // Convertit Utilisateur → UtilisateurResponse
    public UtilisateurResponse toUtilisateurResponse(Utilisateur u) {
        return new UtilisateurResponse(
                u.getId(),
                u.getNom(),
                u.getPrenom(),
                u.getEmail(),
                u.getIdentifiant(),
                u.getContact(),
                u.getDateNaissance(),
                u.getSexe(),
                u.getRole());
    }

    // ─────────────────────────────────────────────────────────────────────
    // Emprunt
    // ─────────────────────────────────────────────────────────────────────

    // Convertit Emprunt → EmpruntResponse
    public EmpruntResponse toEmpruntResponse(Emprunt e) {
        // Récupère le livre via l'exemplaire
        Livre livre = e.getExemplaire().getLivre();

        return new EmpruntResponse(
                e.getId(),
                e.getDateDebut(),
                e.getDateRetourPrevue(),
                e.getDateRetourReelle(),
                e.getStatut(),
                e.getUtilisateur().getId(),
                e.getUtilisateur().getNom(),
                e.getUtilisateur().getPrenom(),
                livre.getId(),
                livre.getTitre(),
                livre.getAuteur(),
                e.getExemplaire().getNumExemplaire());
    }

    // ─────────────────────────────────────────────────────────────────────
    // Réservation
    // ─────────────────────────────────────────────────────────────────────

    // Convertit Reservation → ReservationResponse
    // Appeler .getUtilisateur().getNom() ici force Hibernate à vraiment
    // charger les données (au lieu de laisser passer le proxy technique
    // "ByteBuddyInterceptor" que Jackson ne sait pas transformer en JSON).
    public ReservationResponse toReservationResponse(Reservation r) {
        return new ReservationResponse(
                r.getId(),
                r.getDateReservation(),
                r.getDateConfirmation(),
                r.getStatut(),
                new ReservationResponse.UtilisateurInfo(
                        r.getUtilisateur().getId(),
                        r.getUtilisateur().getNom(),
                        r.getUtilisateur().getPrenom(),
                        r.getUtilisateur().getIdentifiant()),
                new ReservationResponse.LivreInfo(
                        r.getLivre().getId(),
                        r.getLivre().getTitre(),
                        r.getLivre().getAuteur()));
    }

    // ─────────────────────────────────────────────────────────────────────
    // Livre
    // ─────────────────────────────────────────────────────────────────────

    // Convertit Livre → LivreResponse
    public LivreResponse toLivreResponse(Livre l, long exemplairesDisponibles) {
        return new LivreResponse(
                l.getId(),
                l.getTitre(),
                l.getAuteur(),
                l.getEdition(),
                l.getIsbn(),
                l.getCategorie(),
                l.getGenre(),
                l.getLangue(),
                l.getAnneePublication(),
                l.getNombrePages(),
                exemplairesDisponibles);
    }

    // Convertit LivreRequest → Livre (entité neuve, non persistée).
    // `actif` n'est volontairement pas exposé dans le DTO de requête :
    // c'est le service qui décide (true à la création, valeur existante à
    // l'édition).
    public Livre toLivreEntity(LivreRequest r) {
        Livre l = new Livre();
        l.setTitre(r.titre());
        l.setAuteur(r.auteur());
        l.setEdition(r.edition());
        l.setIsbn(r.isbn());
        l.setCategorie(r.categorie());
        l.setGenre(r.genre());
        l.setLangue(r.langue());
        l.setAnneePublication(r.anneePublication());
        l.setNombrePages(r.nombrePages());
        return l;
    }

    // ─────────────────────────────────────────────────────────────────────
    // Exemplaire
    // ─────────────────────────────────────────────────────────────────────

    // Convertit Exemplaire → ExemplaireResponse
    public ExemplaireResponse toExemplaireResponse(Exemplaire x) {
        Livre livre = x.getLivre();
        return new ExemplaireResponse(
                x.getId(),
                x.getNumExemplaire(),
                x.getEtatPhysique(),
                x.getStatutDisponibilite(),
                livre != null ? livre.getId() : null,
                livre != null ? livre.getTitre() : null,
                livre != null ? livre.getAuteur() : null);
    }

    // Convertit ExemplaireRequest → Exemplaire (entité neuve, non persistée).
    // Les valeurs par défaut du modèle sont réappliquées si le client omet les
    // champs (sinon violation de NOT NULL côté base).
    public Exemplaire toExemplaireEntity(ExemplaireRequest r) {
        Exemplaire x = new Exemplaire();
        x.setNumExemplaire(r.numExemplaire());
        x.setEtatPhysique(r.etatPhysique() != null
                ? r.etatPhysique()
                : Exemplaire.EtatPhysique.BON_ETAT);
        x.setStatutDisponibilite(r.statutDisponibilite() != null
                ? r.statutDisponibilite()
                : Exemplaire.StatutDisponibilite.DISPONIBLE);
        return x;
    }

    // ─────────────────────────────────────────────────────────────────────
    // Amende
    // ─────────────────────────────────────────────────────────────────────

    // Convertit Amende → AmendeResponse (structure imbriquée attendue par
    // le frontend : amende.emprunt.utilisateur / amende.emprunt.exemplaire.livre)
    public AmendeResponse toAmendeResponse(Amende a) {
        Emprunt e = a.getEmprunt();

        AmendeResponse.EmpruntInfo empruntInfo = null;
        if (e != null) {
            AmendeResponse.UtilisateurInfo utilisateurInfo = null;
            if (e.getUtilisateur() != null) {
                utilisateurInfo = new AmendeResponse.UtilisateurInfo(
                        e.getUtilisateur().getId(),
                        e.getUtilisateur().getNom(),
                        e.getUtilisateur().getPrenom());
            }

            AmendeResponse.ExemplaireInfo exemplaireInfo = null;
            if (e.getExemplaire() != null) {
                Livre livre = e.getExemplaire().getLivre();
                exemplaireInfo = new AmendeResponse.ExemplaireInfo(
                        e.getExemplaire().getNumExemplaire(),
                        livre != null
                                ? new AmendeResponse.LivreInfo(livre.getTitre())
                                : null);
            }

            empruntInfo = new AmendeResponse.EmpruntInfo(
                    e.getId(), utilisateurInfo, exemplaireInfo);
        }

        return new AmendeResponse(
                a.getId(),
                a.getMontant(),
                a.getRaison(),
                a.getDate(),
                a.getStatut(),
                empruntInfo);
    }

    // ─────────────────────────────────────────────────────────────────────
    // Paiement
    // ─────────────────────────────────────────────────────────────────────

    // Convertit Paiement → PaiementResponse.
    // Un paiement est lié soit à un abonnement (→utilisateur), soit à une
    // amende (→emprunt→utilisateur) : on expose l'identifiant de la branche
    // renseignée et l'utilisateur concerné.
    public PaiementResponse toPaiementResponse(Paiement p) {
        Integer abonnementId = null;
        Integer amendeId = null;
        Integer utilisateurId = null;

        if (p.getAbonnement() != null) {
            abonnementId = p.getAbonnement().getId();
            if (p.getAbonnement().getUtilisateur() != null) {
                utilisateurId = p.getAbonnement().getUtilisateur().getId();
            }
        }

        if (p.getAmende() != null) {
            amendeId = p.getAmende().getId();
            if (utilisateurId == null
                    && p.getAmende().getEmprunt() != null
                    && p.getAmende().getEmprunt().getUtilisateur() != null) {
                utilisateurId = p.getAmende().getEmprunt().getUtilisateur().getId();
            }
        }

        return new PaiementResponse(
                p.getId(),
                p.getMontant(),
                p.getDatePaiement(),
                p.getMethodePaiement(),
                p.getStatut(),
                abonnementId,
                amendeId,
                utilisateurId);
    }

    // ─────────────────────────────────────────────────────────────────────
    // Abonnement
    // ─────────────────────────────────────────────────────────────────────

    // Convertit Abonnement → AbonnementResponse
    public AbonnementResponse toAbonnementResponse(Abonnement a) {
        AbonnementResponse.UtilisateurInfo utilisateurInfo = null;
        if (a.getUtilisateur() != null) {
            utilisateurInfo = new AbonnementResponse.UtilisateurInfo(
                    a.getUtilisateur().getId(),
                    a.getUtilisateur().getNom(),
                    a.getUtilisateur().getPrenom(),
                    a.getUtilisateur().getIdentifiant());
        }

        return new AbonnementResponse(
                a.getId(),
                a.getType(),
                a.getDateDebut(),
                a.getDateFin(),
                a.getStatutPaiement(),
                a.getMontant(),
                utilisateurInfo);
    }

    // Convertit AbonnementRequest → Abonnement (entité neuve, non persistée).
    // L'utilisateur est associé par le service (jamais par le client).
    public Abonnement toAbonnementEntity(AbonnementRequest r) {
        Abonnement a = new Abonnement();
        a.setType(r.type());
        a.setDateDebut(r.dateDebut());
        a.setDateFin(r.dateFin());
        // Si le client n'envoie pas de statut, on garde la valeur par défaut
        // du modèle (EN_ATTENTE) au lieu d'écrire null en base.
        if (r.statutPaiement() != null) {
            a.setStatutPaiement(r.statutPaiement());
        }
        a.setMontant(r.montant());
        return a;
    }

    // ─────────────────────────────────────────────────────────────────────
    // Notification
    // ─────────────────────────────────────────────────────────────────────

    // Convertit Notification → NotificationResponse
    public NotificationResponse toNotificationResponse(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getType(),
                n.getContenu(),
                n.getDate(),
                n.getStatut(),
                n.getUtilisateur() != null ? n.getUtilisateur().getId() : null,
                n.getUtilisateur() != null ? n.getUtilisateur().getNom() : null,
                n.getUtilisateur() != null ? n.getUtilisateur().getPrenom() : null);
    }

    // ─────────────────────────────────────────────────────────────────────
    // Historique
    // ─────────────────────────────────────────────────────────────────────

    // Convertit Historique → HistoriqueResponse (relations → identifiants)
    public HistoriqueResponse toHistoriqueResponse(Historique h) {
        return new HistoriqueResponse(
                h.getId(),
                h.getDateMouvement(),
                h.getType(),
                h.getDescription(),
                h.getUtilisateur() != null ? h.getUtilisateur().getId() : null,
                h.getUtilisateur() != null ? h.getUtilisateur().getNom() : null,
                h.getUtilisateur() != null ? h.getUtilisateur().getPrenom() : null,
                h.getEmprunt() != null ? h.getEmprunt().getId() : null,
                h.getLivre() != null ? h.getLivre().getId() : null,
                h.getLivre() != null ? h.getLivre().getTitre() : null,
                h.getReservation() != null ? h.getReservation().getId() : null);
    }

    // ─────────────────────────────────────────────────────────────────────
    // Pagination (P2.3)
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Convertit une {@code Page} d'entités en {@code Page} de DTOs en conservant
     * TOUTES les métadonnées de pagination : {@code content}, {@code totalElements},
     * {@code totalPages}, {@code number}, {@code size}, {@code first},
     * {@code last}, {@code empty}. C'est exactement le contrat JSON attendu par
     * le frontend Angular ({@code PageResponse<T>}).
     *
     * <p>
     * Exemple :
     * 
     * <pre>{@code
     * mapper.toPageResponse(empruntService.findAll(pageable), mapper::toEmpruntResponse)
     * }</pre>
     *
     * <p>
     * {@link Page#map(Function)} ré-applique la fonction de conversion sur le
     * contenu tout en préservant le {@code Pageable} et le total : aucun
     * comptage supplémentaire n'est déclenché.
     *
     * @param page         page d'entités (peut être {@code null})
     * @param convertisseur entité → DTO (ex. {@code mapper::toEmpruntResponse})
     * @return la page de DTOs, jamais {@code null}
     */
    public <E, D> Page<D> toPageResponse(Page<E> page, Function<E, D> convertisseur) {
        if (page == null) {
            return Page.empty();
        }
        return page.map(convertisseur);
    }
}
