package com.bibliotheque.bibesta.repository;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.model.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AUDIT P2.3 — PAGINATION JPA (emprunt, reservation, amende, paiement,
 * abonnement, notification, historique).
 *
 * Ce test vérifie, sur la vraie couche JPA (H2 + Hibernate + Spring Data) :
 *
 *   1. CONTRAT DE PAGE : `size` / `content.size()` / `totalElements` /
 *      `totalPages` / `number` / `last` correspondent aux données.
 *   2. TRI : le tri demandé (Sort du Pageable, ou OrderBy cuit dans le nom de
 *      méthode) est bien appliqué — donc pas seulement ignoré silencieusement.
 *   3. SQL : la pagination est faite CÔTÉ SQL (LIMIT/OFFSET), et le COUNT ne
 *      transporte JAMAIS le @EntityGraph (sinon le COUNT ferait les mêmes
 *      7 jointures que la page : c'est exactement le coût qu'on élimine).
 *   4. open-in-view=false : mapper/sérialiser le contenu d'une page HORS
 *      transaction ne lève pas de LazyInitializationException.
 *   5. INDEX : les index déclarés (@Table(indexes = …)) existent réellement
 *      dans le schéma généré — c'est ce qui garantit que les colonnes de
 *      filtre sont bien indexées en production.
 *
 * ── PARTAGE DE CONTEXTE (volontaire) ───────────────────────────────────────
 * Les annotations de test sont IDENTIQUES à celles de FetchPlanIntegrityTest
 * (mêmes clés de propriétés → même clé de cache Spring) : un seul contexte
 * Spring est donc instancié pour les deux classes (une seule création de
 * schéma), et on réutilise son StatementInspector (SqlCapture) pour lire le
 * SQL réellement émis. L'exécution de cette classe seule reste autonome :
 * elle sème ses propres données (seed idempotent par clé naturelle).
 */
@SpringBootTest
@ActiveProfiles("test")
@org.springframework.test.context.TestPropertySource(properties = {
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "spring.jpa.properties.hibernate.query.fail_on_pagination_over_collection_fetch=true",
        "spring.jpa.properties.hibernate.session_factory.statement_inspector="
                + "com.bibliotheque.bibesta.repository.FetchPlanIntegrityTest$SqlCapture"
})
class PaginationIntegrityTest {

    private static final String IDENTIFIANT = "pagination-p2-3";
    private static final String ISBN = "9780000000001";

    private static final int NB_EMPRUNTS = 7;
    private static final int NB_RESERVATIONS = 5;
    private static final int NB_AMENDES = 3;
    private static final int NB_ABONNEMENTS = 4;
    private static final int NB_PAIEMENTS = 4;
    private static final int NB_NOTIFICATIONS = 4;
    private static final int NB_NOTIFICATIONS_NON_LUES = 3;
    private static final int NB_HISTORIQUES = 4;

    @Autowired private EntityManagerFactory emf;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private Mapper mapper;

    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private LivreRepository livreRepository;
    @Autowired private ExemplaireRepository exemplaireRepository;
    @Autowired private EmpruntRepository empruntRepository;
    @Autowired private AmendeRepository amendeRepository;
    @Autowired private AbonnementRepository abonnementRepository;
    @Autowired private PaiementRepository paiementRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private HistoriqueRepository historiqueRepository;

    private Statistics stats;
    private Integer utilisateurId;

    // ─────────────────────────────────────────────────────────────
    // Jeu de données dédié (isolé par identifiant unique)
    // ─────────────────────────────────────────────────────────────

    @BeforeEach
    void seed() {
        stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);

        // Seed idempotent : le contexte Spring (et la base H2) est partagé avec
        // les autres classes de test. On se repère par une clé naturelle unique.
        Optional<Utilisateur> existant = utilisateurRepository.findByIdentifiant(IDENTIFIANT);
        if (existant.isPresent()) {
            utilisateurId = existant.get().getId();
            return;
        }

        Utilisateur u = new Utilisateur();
        u.setNom("Pagination");
        u.setPrenom("Test");
        u.setDateNaissance(LocalDate.of(1999, 5, 5));
        u.setSexe("F");
        u.setEmail("pagination.p23@test.sn");
        u.setIdentifiant(IDENTIFIANT);
        u.setMotDePasse("hash-factice");
        u.setRole(Utilisateur.Role.ETUDIANT);
        u.setStatut(Utilisateur.Statut.ACTIF);
        u = utilisateurRepository.save(u);
        utilisateurId = u.getId();

        Livre livre = new Livre();
        livre.setTitre("Pagination Test");
        livre.setAuteur("DB");
        livre.setIsbn(ISBN);
        livre.setActif(true);
        livre = livreRepository.save(livre);

        Exemplaire exemplaire = new Exemplaire();
        exemplaire.setNumExemplaire("EX-P23");
        exemplaire.setLivre(livre);
        exemplaire = exemplaireRepository.save(exemplaire);

        // 7 emprunts : dateDebut strictement croissante → tri vérifiable.
        // statuts : 4 EN_COURS, 2 RETOURNE, 1 EN_RETARD (retour prévu dépassé).
        Emprunt[] emprunts = new Emprunt[NB_EMPRUNTS];
        for (int i = 1; i <= NB_EMPRUNTS; i++) {
            Emprunt e = new Emprunt();
            e.setUtilisateur(u);
            e.setExemplaire(exemplaire);
            e.setDateDebut(LocalDate.now().minusDays(8L - i));
            if (i == NB_EMPRUNTS) {
                e.setStatut(Emprunt.Statut.EN_RETARD);
                e.setDateRetourPrevue(LocalDate.now().minusDays(2));
            } else {
                e.setStatut(i <= 4 ? Emprunt.Statut.EN_COURS : Emprunt.Statut.RETOURNE);
                e.setDateRetourPrevue(LocalDate.now().plusDays(10));
                if (i > 4) {
                    e.setDateRetourReelle(LocalDate.now().minusDays(1));
                }
            }
            emprunts[i - 1] = empruntRepository.save(e);
        }

        // 3 amendes (1 par emprunt — contrainte unique sur emprunt_id)
        Amende.Statut[] statutsAmende = {
                Amende.Statut.EN_ATTENTE, Amende.Statut.PAYEE, Amende.Statut.EN_ATTENTE};
        Amende[] amendes = new Amende[NB_AMENDES];
        for (int i = 0; i < NB_AMENDES; i++) {
            Amende a = new Amende();
            a.setEmprunt(emprunts[i]);
            a.setMontant(new BigDecimal("500"));
            a.setRaison("Retard");
            a.setDate(LocalDate.now().minusDays(NB_AMENDES - i));
            a.setStatut(statutsAmende[i]);
            amendes[i] = amendeRepository.save(a);
        }

        // 5 réservations sur le même livre (file d'attente FIFO)
        Reservation.Statut[] statutsResa = {
                Reservation.Statut.EN_ATTENTE, Reservation.Statut.EN_ATTENTE,
                Reservation.Statut.EN_ATTENTE, Reservation.Statut.CONFIRMEE,
                Reservation.Statut.ANNULEE};
        for (int i = 1; i <= NB_RESERVATIONS; i++) {
            Reservation r = new Reservation();
            r.setUtilisateur(u);
            r.setLivre(livre);
            r.setDateReservation(LocalDate.now().minusDays(NB_RESERVATIONS - i));
            r.setStatut(statutsResa[i - 1]);
            reservationRepository.save(r);
        }

        // 4 abonnements
        Abonnement.StatutPaiement[] statutsAbo = {
                Abonnement.StatutPaiement.PAYE, Abonnement.StatutPaiement.EN_ATTENTE,
                Abonnement.StatutPaiement.EXPIRE, Abonnement.StatutPaiement.PAYE};
        Abonnement[] abonnements = new Abonnement[NB_ABONNEMENTS];
        for (int i = 0; i < NB_ABONNEMENTS; i++) {
            Abonnement ab = new Abonnement();
            ab.setUtilisateur(u);
            ab.setType("MENSUEL");
            ab.setDateDebut(LocalDate.now().minusMonths(i + 1L));
            ab.setDateFin(LocalDate.now().plusMonths(i + 1L));
            ab.setMontant(new BigDecimal("5000"));
            ab.setStatutPaiement(statutsAbo[i]);
            abonnements[i] = abonnementRepository.save(ab);
        }

        // 4 paiements : 2 via abonnement + 2 via amende (les 2 branches du
        // filtre utilisateur de PaiementRepository#findAllByUtilisateurId).
        Paiement p1 = new Paiement();
        p1.setAbonnement(abonnements[0]);
        p1.setMontant(new BigDecimal("5000"));
        p1.setDatePaiement(LocalDate.now().minusDays(4));
        p1.setMethodePaiement(Paiement.MethodePaiement.ESPECES);
        p1.setStatut(Paiement.Statut.EFFECTUE);
        paiementRepository.save(p1);

        Paiement p2 = new Paiement();
        p2.setAbonnement(abonnements[1]);
        p2.setMontant(new BigDecimal("5000"));
        p2.setDatePaiement(LocalDate.now().minusDays(3));
        p2.setMethodePaiement(Paiement.MethodePaiement.ESPECES);
        p2.setStatut(Paiement.Statut.EN_ATTENTE);
        paiementRepository.save(p2);

        Paiement p3 = new Paiement();
        p3.setAmende(amendes[0]);
        p3.setMontant(new BigDecimal("500"));
        p3.setDatePaiement(LocalDate.now().minusDays(2));
        p3.setMethodePaiement(Paiement.MethodePaiement.ESPECES);
        p3.setStatut(Paiement.Statut.EFFECTUE);
        paiementRepository.save(p3);

        Paiement p4 = new Paiement();
        p4.setAmende(amendes[1]);
        p4.setMontant(new BigDecimal("500"));
        p4.setDatePaiement(LocalDate.now().minusDays(1));
        p4.setMethodePaiement(Paiement.MethodePaiement.ESPECES);
        p4.setStatut(Paiement.Statut.EFFECTUE);
        paiementRepository.save(p4);

        // 4 notifications dont 3 NON_LU (badge Angular)
        for (int i = 1; i <= NB_NOTIFICATIONS; i++) {
            Notification n = new Notification();
            n.setUtilisateur(u);
            n.setType(Notification.Type.RETARD);
            n.setContenu("Notification " + i);
            n.setDate(LocalDate.now().minusDays(NB_NOTIFICATIONS - i));
            n.setStatut(i == NB_NOTIFICATIONS ? Notification.Statut.LU : Notification.Statut.NON_LU);
            notificationRepository.save(n);
        }

        // 4 lignes d'historique (dates décroissantes vérifiables)
        for (int i = 1; i <= NB_HISTORIQUES; i++) {
            Historique h = new Historique();
            h.setUtilisateur(u);
            h.setType(Historique.Type.EMPRUNT);
            h.setDescription("Mouvement " + i);
            h.setDateMouvement(LocalDateTime.now().minusDays(NB_HISTORIQUES - i));
            h.setLivre(livre);
            historiqueRepository.save(h);
        }
    }

    private long countStatements(Runnable action) {
        long before = stats.getPrepareStatementCount();
        action.run();
        return stats.getPrepareStatementCount() - before;
    }

    /**
     * Le COUNT exécuté par Spring Data pour une page : première requête émise
     * dont le texte commence par « select count( ».
     */
    private String sqlDeComptage(List<String> sqls) {
        return sqls.stream()
                .filter(s -> s.toLowerCase().trim().startsWith("select count("))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "Aucun SELECT COUNT émis — page pleine attendue : " + sqls));
    }

    // ─────────────────────────────────────────────────────────────
    // 1) Contrat de page : size / totalElements / totalPages / number
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Emprunt : 3 par page sur 7 → 3 pages, totalElements=7, tri appliqué")
    void emprunts_page_size_total_tri() {
        Pageable premiere = PageRequest.of(0, 3, Sort.by("dateDebut").descending());
        Page<Emprunt> p0 = empruntRepository.findByUtilisateurId(utilisateurId, premiere);

        assertEquals(3, p0.getSize(), "size = taille demandée");
        assertEquals(3, p0.getContent().size(), "page pleine → LIMIT 3 en SQL");
        assertEquals(NB_EMPRUNTS, p0.getTotalElements(), "totalElements = COUNT réel");
        assertEquals(3, p0.getTotalPages());
        assertEquals(0, p0.getNumber());
        assertFalse(p0.isLast());

        // tri décroissant effectivement appliqué
        List<LocalDate> dates = p0.getContent().stream().map(Emprunt::getDateDebut).toList();
        assertTrue(!dates.get(0).isBefore(dates.get(1)) && !dates.get(1).isBefore(dates.get(2)),
                "dateDebut doit décroître : " + dates);

        // dernière page partielle
        Page<Emprunt> p2 = empruntRepository.findByUtilisateurId(utilisateurId,
                PageRequest.of(2, 3, Sort.by("dateDebut").descending()));
        assertEquals(1, p2.getContent().size(), "dernière page partielle : 7 = 3 + 3 + 1");
        assertTrue(p2.isLast());
        assertEquals(2, p2.getNumber());

        // page hors bornes : contenu vide, mais totalElements conservé
        Page<Emprunt> horsBornes = empruntRepository.findByUtilisateurId(utilisateurId,
                PageRequest.of(9, 3));
        assertTrue(horsBornes.getContent().isEmpty());
        assertEquals(NB_EMPRUNTS, horsBornes.getTotalElements());
    }

    @Test
    @DisplayName("Emprunt : tri ascendant + tri par id desc (Sort du Pageable)")
    void emprunts_tri_ascendant_et_par_id() {
        Page<Emprunt> asc = empruntRepository.findByUtilisateurId(utilisateurId,
                PageRequest.of(0, NB_EMPRUNTS, Sort.by("dateDebut").ascending()));
        List<LocalDate> dates = asc.getContent().stream().map(Emprunt::getDateDebut).toList();
        for (int i = 1; i < dates.size(); i++) {
            assertFalse(dates.get(i).isBefore(dates.get(i - 1)),
                    "dateDebut doit croître : " + dates);
        }

        Page<Emprunt> descId = empruntRepository.findByUtilisateurId(utilisateurId,
                PageRequest.of(0, NB_EMPRUNTS, Sort.by("id").descending()));
        List<Integer> ids = descId.getContent().stream().map(Emprunt::getId).toList();
        for (int i = 1; i < ids.size(); i++) {
            assertTrue(ids.get(i) < ids.get(i - 1), "id doit décroître : " + ids);
        }
    }

    @Test
    @DisplayName("Emprunt : filtre statut paginé (EN_COURS=4, EN_RETARD=1)")
    void emprunts_filtre_statut_pagine() {
        Page<Emprunt> enCours = empruntRepository.findByStatut(Emprunt.Statut.EN_COURS,
                PageRequest.of(0, 2));
        assertEquals(2, enCours.getContent().size());
        // >= 4 : d'autres classes de test peuvent semer des emprunts EN_COURS
        // (le contexte et la base H2 sont partagés entre classes).
        assertTrue(enCours.getTotalElements() >= 4,
                "au moins les 4 emprunts EN_COURS semés ici (trouvé "
                        + enCours.getTotalElements() + ")");

        Page<Emprunt> parUtilisateurEtStatut =
                empruntRepository.findByUtilisateurIdAndStatut(utilisateurId,
                        Emprunt.Statut.EN_RETARD, PageRequest.of(0, 5));
        assertEquals(1, parUtilisateurEtStatut.getTotalElements());

        Page<Emprunt> retards = empruntRepository.findByStatutAndDateRetourPrevueBefore(
                Emprunt.Statut.EN_RETARD, LocalDate.now(), PageRequest.of(0, 5));
        assertTrue(retards.getTotalElements() >= 1);
    }

    @Test
    @DisplayName("Reservation : page + filtre livre/statut + file FIFO triée")
    void reservations_page_et_filtres() {
        Page<Reservation> toutes = reservationRepository.findByUtilisateurId(utilisateurId,
                PageRequest.of(0, 2));
        assertEquals(2, toutes.getContent().size());
        assertEquals(NB_RESERVATIONS, toutes.getTotalElements());
        assertEquals(3, toutes.getTotalPages());

        Page<Reservation> parLivre = reservationRepository.findByLivreIdAndStatut(
                toutes.getContent().get(0).getLivre().getId(),
                Reservation.Statut.EN_ATTENTE, PageRequest.of(0, 2));
        assertEquals(3, parLivre.getTotalElements());

        Page<Reservation> fifo = reservationRepository.findByLivreIdAndStatutOrderByDateReservationAsc(
                toutes.getContent().get(0).getLivre().getId(),
                Reservation.Statut.EN_ATTENTE, PageRequest.of(0, 10));
        List<LocalDate> dates = fifo.getContent().stream().map(Reservation::getDateReservation).toList();
        for (int i = 1; i < dates.size(); i++) {
            assertFalse(dates.get(i).isBefore(dates.get(i - 1)),
                    "file d'attente FIFO (dateReservation ASC) : " + dates);
        }
    }

    @Test
    @DisplayName("Amende / Paiement / Abonnement / Notification : totalElements exacts")
    void pages_metier_totalElements() {
        Page<Amende> amendes = amendeRepository.findByEmpruntUtilisateurId(utilisateurId,
                PageRequest.of(0, 2));
        assertEquals(2, amendes.getContent().size());
        assertEquals(NB_AMENDES, amendes.getTotalElements());
        assertEquals(2, amendes.getTotalPages());

        Page<Amende> payees = amendeRepository.findByEmpruntUtilisateurIdAndStatut(utilisateurId,
                Amende.Statut.PAYEE, PageRequest.of(0, 5));
        assertEquals(1, payees.getTotalElements());

        Page<Paiement> paiements = paiementRepository.findAllByUtilisateurId(utilisateurId,
                PageRequest.of(0, 3));
        assertEquals(3, paiements.getContent().size());
        assertEquals(NB_PAIEMENTS, paiements.getTotalElements(), "2 abonnements + 2 amendes");
        assertEquals(2, paiements.getTotalPages());

        Page<Abonnement> abonnements = abonnementRepository.findByUtilisateurId(utilisateurId,
                PageRequest.of(0, 2, Sort.by("dateDebut").descending()));
        assertEquals(NB_ABONNEMENTS, abonnements.getTotalElements());

        Page<Abonnement> abosPayes = abonnementRepository.findByStatutPaiement(
                Abonnement.StatutPaiement.PAYE, PageRequest.of(0, 10));
        assertTrue(abosPayes.getTotalElements() >= 2);

        Page<Notification> nonLues = notificationRepository.findByUtilisateurIdAndStatut(
                utilisateurId, Notification.Statut.NON_LU, PageRequest.of(0, 2));
        assertEquals(2, nonLues.getContent().size());
        assertEquals(NB_NOTIFICATIONS_NON_LUES, nonLues.getTotalElements());

        Page<Historique> historiques =
                historiqueRepository.findByUtilisateurIdOrderByDateMouvementDesc(
                        utilisateurId, PageRequest.of(0, 2));
        assertEquals(NB_HISTORIQUES, historiques.getTotalElements());
        List<LocalDateTime> mouvements = historiques.getContent().stream()
                .map(Historique::getDateMouvement).toList();
        assertEquals(2, mouvements.size());
        assertTrue(mouvements.get(0).isAfter(mouvements.get(1)), "tri DESC attendu : " + mouvements);
    }

    // ─────────────────────────────────────────────────────────────
    // 2) Optimisation des COUNT : jamais de fetch join dans le COUNT
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Page<Amende> : 2 requêtes (page + COUNT), et le COUNT n'embarque PAS le graphe")
    void amende_count_sans_graphe() {
        FetchPlanIntegrityTest.SqlCapture.reset();

        long requetes = countStatements(() -> amendeRepository.findAll(PageRequest.of(0, 2)));
        List<String> sqls = FetchPlanIntegrityTest.SqlCapture.statements();

        assertEquals(2, requetes, "1 SELECT page + 1 SELECT COUNT (trouvé " + sqls + ")");

        String count = sqlDeComptage(sqls).toLowerCase();
        assertFalse(count.contains(" join "),
                "le COUNT ne doit faire AUCUNE jointure (le graphe @EntityGraph ne "
                        + "s'applique qu'à la requête de contenu) : " + count);
        assertFalse(count.contains("exemplaire") || count.contains("livre"),
                "le COUNT ne doit pas transporter les branches du graphe : " + count);
    }

    @Test
    @DisplayName("Page<Paiement> utilisateur : countQuery explicite en LEFT JOIN (page 2)")
    void paiement_count_query_trimmee() {
        FetchPlanIntegrityTest.SqlCapture.reset();

        // Page 2 (offset > 0) : le COUNT est TOUJOURS exécuté (pas de
        // court-circuit de PageableExecutionUtils) — c'est le cas qui révélait
        // le sous-comptage (3 au lieu de 4) avec des jointures implicites.
        long requetes = countStatements(() -> {
            Page<Paiement> page = paiementRepository
                    .findAllByUtilisateurId(utilisateurId, PageRequest.of(1, 2));
            assertEquals(2, page.getContent().size(), "page 2 : 4 paiements → 2 + 2");
            assertEquals(NB_PAIEMENTS, page.getTotalElements(), "2 abonnements + 2 amendes");
            assertEquals(2, page.getTotalPages());
        });
        List<String> sqls = FetchPlanIntegrityTest.SqlCapture.statements();

        assertEquals(2, requetes, "1 SELECT page + 1 SELECT COUNT (trouvé " + sqls + ")");

        String count = sqlDeComptage(sqls).toLowerCase();
        assertFalse(count.contains("fetch"),
                "le countQuery explicite ne doit contenir aucun FETCH : " + count);
        assertTrue(count.contains("left join"),
                "les jointures du COUNT doivent être des LEFT JOIN explicites "
                        + "(sinon les paiements d'une seule branche sont exclus) : " + count);
        assertFalse(count.contains("exemplaire") || count.contains("livre"),
                "branches du graphe inutiles au prédicat retirées du COUNT : " + count);

        // La requête de contenu, elle, porte bien le graphe complet (1 requête
        // pour tout le DTO, pas de N+1 après la page).
        String contenu = sqls.stream()
                .filter(s -> !s.toLowerCase().trim().startsWith("select count("))
                .findFirst().orElseThrow();
        assertTrue(contenu.toLowerCase().contains("left join"),
                "la page doit pré-charger le graphe en 1 seule requête : " + contenu);
    }

    @Test
    @DisplayName("COUNT de badge : countByUtilisateurIdAndStatut en 1 seule requête")
    void count_badge_notifications_une_requete() {
        assertEquals(1, countStatements(() -> {
            long n = notificationRepository.countByUtilisateurIdAndStatut(
                    utilisateurId, Notification.Statut.NON_LU);
            assertEquals(NB_NOTIFICATIONS_NON_LUES, n);
        }), "un COUNT dérivé = une seule requête (pas de chargement d'entités)");
    }

    // ─────────────────────────────────────────────────────────────
    // 3) open-in-view=false : aucune LazyInitializationException sur une page
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Contenu de page mappé/sérialisé HORS transaction : aucune LIE")
    void contenu_de_page_mappable_hors_transaction() {
        // La classe n'est PAS @Transactional : chaque appel de repository ouvre
        // et referme sa propre transaction, exactement comme en production avec
        // spring.jpa.open-in-view=false. Toute relation lazy non pré-chargée par
        // le graphe lèverait ici LazyInitializationException.

        Page<Emprunt> emprunts = empruntRepository.findByUtilisateurId(utilisateurId,
                PageRequest.of(0, 3, Sort.by("dateDebut").descending()));
        assertDoesNotThrow(() -> emprunts.getContent().forEach(mapper::toEmpruntResponse));

        Page<Reservation> reservations = reservationRepository.findByUtilisateurId(utilisateurId,
                PageRequest.of(0, 3));
        assertDoesNotThrow(() -> reservations.getContent().forEach(mapper::toReservationResponse));

        Page<Historique> historiques =
                historiqueRepository.findByUtilisateurIdOrderByDateMouvementDesc(
                        utilisateurId, PageRequest.of(0, 2));
        assertDoesNotThrow(() -> historiques.getContent().forEach(mapper::toHistoriqueResponse));

        Page<Amende> amendes = amendeRepository.findByEmpruntUtilisateurId(utilisateurId,
                PageRequest.of(0, 3));
        assertDoesNotThrow(() -> objectMapper.writeValueAsString(amendes.getContent()));

        Page<Paiement> paiements = paiementRepository.findAllByUtilisateurId(utilisateurId,
                PageRequest.of(0, 4));
        assertDoesNotThrow(() -> objectMapper.writeValueAsString(paiements.getContent()));

        Page<Abonnement> abonnements = abonnementRepository.findByUtilisateurId(utilisateurId,
                PageRequest.of(0, 4));
        assertDoesNotThrow(() -> objectMapper.writeValueAsString(abonnements.getContent()));

        Page<Notification> notifications = notificationRepository.findByUtilisateurId(
                utilisateurId, PageRequest.of(0, 4));
        assertDoesNotThrow(() -> objectMapper.writeValueAsString(notifications.getContent()));
    }

    @Test
    @DisplayName("Page<Xxx> : sort en profondeur (utilisateur.nom) reste résolu hors transaction")
    void page_triee_sur_colonne_de_jointure_sans_lie() {
        // GET /utilisateurs?sort=nom lit utilisateur.nom : le tri doit être fait
        // en SQL (ORDER BY utilisateur.nom) et la page rester mappable hors
        // transaction. Ici on vérifie l'équivalent sur Abonnement (graphe *ToOne).
        Pageable pageable = PageRequest.of(0, 2, Sort.by("utilisateur.nom").descending());
        Page<Abonnement> page = abonnementRepository.findAll(pageable);
        assertNotNull(page);
        assertDoesNotThrow(() -> objectMapper.writeValueAsString(page.getContent()));
    }

    // ─────────────────────────────────────────────────────────────
    // 4) Index réellement présents dans le schéma (colonnes de filtre)
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Index de pagination créés par le DDL (emprunt, reservation, amende, paiement, abonnement, notification, historique)")
    void index_de_pagination_presents_en_base() {
        Map<String, List<String>> attendus = Map.of(
                "EMPRUNT", List.of(
                        "idx_emprunt_utilisateur_statut", "idx_emprunt_statut",
                        "idx_emprunt_statut_retour_prevue", "idx_emprunt_exemplaire_statut",
                        "idx_emprunt_date_debut"),
                "RESERVATION", List.of(
                        "idx_reservation_utilisateur_statut", "idx_reservation_livre_statut_date",
                        "idx_reservation_statut"),
                "AMENDE", List.of("idx_amende_statut", "idx_amende_date"),
                "PAIEMENT", List.of(
                        "idx_paiement_statut", "idx_paiement_abonnement", "idx_paiement_amende",
                        "idx_paiement_date"),
                "ABONNEMENT", List.of(
                        "idx_abonnement_utilisateur_statut", "idx_abonnement_statut",
                        "idx_abonnement_date_fin"),
                "NOTIFICATION", List.of(
                        "idx_notification_utilisateur_statut", "idx_notification_utilisateur_date",
                        "idx_notification_statut"),
                "HISTORIQUE", List.of(
                        "idx_historique_utilisateur_date", "idx_historique_type",
                        "idx_historique_livre_date"));

        try (jakarta.persistence.EntityManager em = emf.createEntityManager()) {
            attendus.forEach((table, indexAttendus) -> {
                @SuppressWarnings("unchecked")
                List<String> presents = em.createNativeQuery(
                                "SELECT INDEX_NAME FROM INFORMATION_SCHEMA.INDEXES WHERE TABLE_NAME = :t")
                        .setParameter("t", table)
                        .getResultList();

                List<String> presentsMinuscule = presents.stream()
                        .map(String::toLowerCase).toList();

                indexAttendus.forEach(index -> assertTrue(
                        presentsMinuscule.contains(index),
                        "index manquant sur " + table + " : " + index
                                + " (présents : " + presentsMinuscule + ")"));
            });
        }
    }
}
