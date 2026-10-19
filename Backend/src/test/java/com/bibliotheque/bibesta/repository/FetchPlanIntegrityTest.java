package com.bibliotheque.bibesta.repository;

import com.bibliotheque.bibesta.dto.Mapper;
import com.bibliotheque.bibesta.dto.historique.HistoriqueResponse;
import com.bibliotheque.bibesta.model.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * GARDE-FOU JPA (P2.2) — non-régression des fetch plans.
 *
 * 1) Aucun N+1 : chaque méthode de repository « liste » est tenue en 1 seule
 *    requête SQL (compteur Hibernate prepareStatementCount).
 *
 * 2) open-in-view=false : la classe de test n'est PAS @Transactional → chaque
 *    appel de repository ouvre/ferme sa propre transaction, comme en prod.
 *    Toute relation LAZY non pré-chargée par @EntityGraph / JOIN FETCH
 *    déclenche une LazyInitializationException au moment où le mapper DTO
 *    (ou Jackson) la lit.
 *
 * 3) Pagination (P2.3) : les méthodes Page<X> findAll(Pageable) tiennent en
 *    2 requêtes maximum (page + count, le count pouvant être court-circuité
 *    par Spring Data quand la page n'est pas pleine).
 *
 * ── NOTE POUR LA SUITE (P2.2 → DTOs) ──────────────────────────────────────
 * Les tests « *EntiteSerialisable » vérifient la sérialisation Jackson des
 * entités encore retournées brutes par les contrôleurs. Quand un contrôleur
 * passe à son DTO, remplacer l'assertion correspondante par la conversion via
 * le mapper DTO (même garantie : aucune LazyInitializationException).
 * Fait pour l'historique (test historique_dto_serialisable_hors_transaction).
 *
 * ── OUTILS ────────────────────────────────────────────────────────────────
 *  • countStatements(...) / assertSingleQuery(...) : NOMBRE de requêtes
 *    (compteur Hibernate prepareStatementCount).
 *  • SqlCapture : SQL réellement émis, pour vérifier la FORME de la requête
 *    (ex. plus aucune jointure superflue après le trim d'un @EntityGraph).
 */
@SpringBootTest
@ActiveProfiles("test")
@org.springframework.test.context.TestPropertySource(properties = {
        "spring.jpa.properties.hibernate.generate_statistics=true",
        // Sécurité : échoue (au lieu de paginer en mémoire) si un fetch de
        // collection est combiné à un LIMIT/OFFSET.
        "spring.jpa.properties.hibernate.query.fail_on_pagination_over_collection_fetch=true",
        // Capture le SQL réellement émis (voir SqlCapture) : permet de vérifier
        // la FORME de la requête, pas seulement son nombre.
        "spring.jpa.properties.hibernate.session_factory.statement_inspector="
                + "com.bibliotheque.bibesta.repository.FetchPlanIntegrityTest$SqlCapture"
})
class FetchPlanIntegrityTest {

    /**
     * Inspecteur JDBC de test : enregistre le SQL émis par Hibernate.
     * Branché via hibernate.session_factory.statement_inspector.
     * Sert aux assertions de forme de requête (jointures superflues).
     */
    public static class SqlCapture implements StatementInspector {

        private static final List<String> STATEMENTS =
                Collections.synchronizedList(new ArrayList<>());

        @Override
        public String inspect(String sql) {
            STATEMENTS.add(sql);
            return sql;
        }

        static List<String> statements() {
            synchronized (STATEMENTS) {
                return List.copyOf(STATEMENTS);
            }
        }

        static void reset() {
            STATEMENTS.clear();
        }
    }

    private static final int PAGE_SIZE = 2;
    private static final String IDENTIFIANT_TEST = "awa-fetchplan";
    private static final String ISBN_LIVRE_1 = "9782070612758";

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
    // Le contexte Spring (et donc les données H2) est partagé entre les
    // méthodes : le seed est rendu idempotent via des clés naturelles uniques
    // (identifiant / ISBN) plutôt que par un état statique.
    private Integer utilisateurId;
    private Integer livreId;

    // ─────────────────────────────────────────────────────────────
    // Jeu de données
    // ─────────────────────────────────────────────────────────────

    @BeforeEach
    void seed() {
        stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        SqlCapture.reset();

        // Seed idempotent : si le jeu de données est déjà là, on récupère juste
        // les identifiants (le contexte Spring est partagé entre les méthodes).
        Optional<Utilisateur> existant = utilisateurRepository.findByIdentifiant(IDENTIFIANT_TEST);
        if (existant.isPresent()) {
            utilisateurId = existant.get().getId();
            livreId = livreRepository.findByIsbn(ISBN_LIVRE_1).map(Livre::getId).orElse(null);
            return;
        }

        Utilisateur u = new Utilisateur();
        u.setNom("Diallo");
        u.setPrenom("Awa");
        u.setDateNaissance(LocalDate.of(2000, 1, 1));
        u.setSexe("F");
        u.setEmail("awa.fetchplan@test.sn");
        u.setIdentifiant(IDENTIFIANT_TEST);
        u.setMotDePasse("hash-factice");
        u.setRole(Utilisateur.Role.ETUDIANT);
        u.setStatut(Utilisateur.Statut.ACTIF);
        u = utilisateurRepository.save(u);
        utilisateurId = u.getId();

        Livre l1 = new Livre();
        l1.setTitre("Le Petit Prince");
        l1.setAuteur("Saint-Exupéry");
        l1.setIsbn(ISBN_LIVRE_1);
        l1.setActif(true);
        l1 = livreRepository.save(l1);
        livreId = l1.getId();

        Livre l2 = new Livre();
        l2.setTitre("1984");
        l2.setAuteur("Orwell");
        l2.setActif(true);
        l2.setIsbn("9782070368228");
        l2 = livreRepository.save(l2);
        Integer livre2Id = l2.getId();

        Exemplaire x1 = new Exemplaire();
        x1.setNumExemplaire("EX-1");
        x1.setLivre(l1);
        x1 = exemplaireRepository.save(x1);

        Exemplaire x2 = new Exemplaire();
        x2.setNumExemplaire("EX-2");
        x2.setLivre(l1);
        x2 = exemplaireRepository.save(x2);

        Emprunt e1 = new Emprunt();
        e1.setUtilisateur(u);
        e1.setExemplaire(x1);
        e1.setDateDebut(LocalDate.now().minusDays(10));
        e1.setDateRetourPrevue(LocalDate.now().minusDays(3));
        e1.setStatut(Emprunt.Statut.EN_COURS);
        e1 = empruntRepository.save(e1);

        Emprunt e2 = new Emprunt();
        e2.setUtilisateur(u);
        e2.setExemplaire(x2);
        e2.setDateDebut(LocalDate.now().minusDays(2));
        e2.setDateRetourPrevue(LocalDate.now().plusDays(12));
        e2.setStatut(Emprunt.Statut.EN_COURS);
        empruntRepository.save(e2);

        Amende a1 = new Amende();
        a1.setEmprunt(e1);
        a1.setMontant(new BigDecimal("300"));
        a1.setDate(LocalDate.now());
        a1.setRaison("Retard");
        a1.setStatut(Amende.Statut.EN_ATTENTE);
        a1 = amendeRepository.save(a1);

        Abonnement ab = new Abonnement();
        ab.setUtilisateur(u);
        ab.setType("ANNUEL");
        ab.setDateDebut(LocalDate.now().minusMonths(1));
        ab.setDateFin(LocalDate.now().plusMonths(11));
        ab.setMontant(new BigDecimal("10000"));
        ab.setStatutPaiement(Abonnement.StatutPaiement.PAYE);
        ab = abonnementRepository.save(ab);

        Paiement p1 = new Paiement();
        p1.setAbonnement(ab);
        p1.setMontant(new BigDecimal("10000"));
        p1.setDatePaiement(LocalDate.now());
        p1.setMethodePaiement(Paiement.MethodePaiement.ESPECES);
        p1.setStatut(Paiement.Statut.EFFECTUE);
        paiementRepository.save(p1);

        Paiement p2 = new Paiement();
        p2.setAmende(a1);
        p2.setMontant(new BigDecimal("300"));
        p2.setDatePaiement(LocalDate.now());
        p2.setMethodePaiement(Paiement.MethodePaiement.ESPECES);
        p2.setStatut(Paiement.Statut.EFFECTUE);
        paiementRepository.save(p2);

        Reservation r = new Reservation();
        r.setUtilisateur(u);
        r.setLivre(l2);
        r.setDateReservation(LocalDate.now().minusDays(1));
        r.setStatut(Reservation.Statut.EN_ATTENTE);
        r = reservationRepository.save(r);

        Notification n = new Notification();
        n.setUtilisateur(u);
        n.setType(Notification.Type.RETARD);
        n.setContenu("Emprunt en retard");
        n.setDate(LocalDate.now());
        n.setStatut(Notification.Statut.NON_LU);
        notificationRepository.save(n);

        Historique h = new Historique();
        h.setUtilisateur(u);
        h.setType(Historique.Type.EMPRUNT);
        h.setDescription("Emprunt test");
        h.setDateMouvement(LocalDateTime.now());
        h.setEmprunt(e1);
        h.setLivre(l1);
        h.setReservation(r);
        h.setLivre(l2); // on garde la réservation ET le livre renseignés
        historiqueRepository.save(h);
    }

    private long countStatements(Runnable action) {
        long before = stats.getPrepareStatementCount();
        action.run();
        return stats.getPrepareStatementCount() - before;
    }

    private void assertSingleQuery(String label, Runnable action) {
        long n = countStatements(action);
        assertEquals(1, n,
                label + " doit tenir en 1 requête SQL (trouvé " + n + ") — N+1 !");
    }

    // ─────────────────────────────────────────────────────────────
    // 1) Aucun N+1 sur les endpoints de liste
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /emprunts : 1 requête (utilisateur + exemplaire.livre)")
    void emprunts_liste_sans_n_plus_1() {
        assertSingleQuery("empruntRepository.findAll()", () -> empruntRepository.findAll());
    }

    @Test
    @DisplayName("GET /amendes : 1 requête (emprunt.utilisateur + emprunt.exemplaire.livre)")
    void amendes_liste_sans_n_plus_1() {
        assertSingleQuery("amendeRepository.findAll()", () -> amendeRepository.findAll());
    }

    @Test
    @DisplayName("GET /paiements : 1 requête (abonnement.utilisateur + amende.emprunt.exemplaire.livre)")
    void paiements_liste_sans_n_plus_1() {
        assertSingleQuery("paiementRepository.findAll()", () -> paiementRepository.findAll());
    }

    @Test
    @DisplayName("GET /reservations : 1 requête (utilisateur + livre)")
    void reservations_liste_sans_n_plus_1() {
        assertSingleQuery("reservationRepository.findAll()", () -> reservationRepository.findAll());
    }

    @Test
    @DisplayName("GET /abonnements : 1 requête (utilisateur)")
    void abonnements_liste_sans_n_plus_1() {
        assertSingleQuery("abonnementRepository.findAll()", () -> abonnementRepository.findAll());
    }

    @Test
    @DisplayName("GET /notifications/utilisateur/{id} : 1 requête")
    void notifications_liste_sans_n_plus_1() {
        assertSingleQuery("notificationRepository.findByUtilisateurId()",
                () -> notificationRepository.findByUtilisateurId(utilisateurId));
    }

    @Test
    @DisplayName("GET /exemplaires : 1 requête (livre)")
    void exemplaires_liste_sans_n_plus_1() {
        assertSingleQuery("exemplaireRepository.findAll()", () -> exemplaireRepository.findAll());
    }

    @Test
    @DisplayName("GET /historique : 1 requête pour tout l'arbre sérialisé")
    void historique_liste_sans_n_plus_1() {
        assertSingleQuery("historiqueRepository.findByUtilisateurId...",
                () -> historiqueRepository
                        .findByUtilisateurIdOrderByDateMouvementDesc(utilisateurId));
    }

    @Test
    @DisplayName("GET /emprunts/utilisateur/{id} : 1 requête")
    void emprunts_utilisateur_sans_n_plus_1() {
        assertSingleQuery("empruntRepository.findByUtilisateurId()",
                () -> empruntRepository.findByUtilisateurId(utilisateurId));
    }

    @Test
    @DisplayName("GET /emprunts/recent : 1 requête (JOIN FETCH + setMaxResults)")
    void emprunts_recent_sans_n_plus_1() {
        long n = countStatements(() -> empruntRepository
                .findTopByOrderByDateDebutDesc(PageRequest.of(0, 5)));
        assertTrue(n <= 1, "findTopByOrderByDateDebutDesc doit tenir en 1 requête (trouvé " + n + ")");
    }

    @Test
    @DisplayName("Amendes d'un utilisateur : 1 requête (dérivation emprunt.utilisateur.id)")
    void amendes_utilisateur_sans_n_plus_1() {
        assertSingleQuery("amendeRepository.findByEmpruntUtilisateurId()",
                () -> amendeRepository.findByEmpruntUtilisateurId(utilisateurId));
    }

    @Test
    @DisplayName("Paiements d'un utilisateur (2 branches LEFT JOIN FETCH) : 2 requêtes max")
    void paiements_utilisateur_sans_n_plus_1() {
        // P2.3 : la liste non paginée a été remplacée par Page<>. On vérifie
        // donc 2 requêtes max (page + COUNT quand la page est pleine) — jamais
        // une requête par paiement (N+1).
        long n = countStatements(() -> paiementRepository
                .findAllByUtilisateurId(utilisateurId, PageRequest.of(0, 2)));
        assertTrue(n <= 2,
                "findAllByUtilisateurId doit tenir en 2 requêtes max (trouvé " + n + ")");
    }

    @Test
    @DisplayName("Comptage groupé des exemplaires disponibles : 1 requête pour N livres")
    void comptage_exemplaires_disponibles_sans_n_plus_1() {
        assertSingleQuery("exemplaireRepository.countDisponiblesParLivreIds()",
                () -> exemplaireRepository.countDisponiblesParLivreIds(
                        List.of(livreId),
                        Exemplaire.StatutDisponibilite.DISPONIBLE));
    }

    // ─────────────────────────────────────────────────────────────
    // 2) open-in-view=false : sérialisation hors transaction
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("DTO Emprunt : mapper exécutable hors transaction")
    void dto_emprunt_mappable_hors_transaction() {
        List<Emprunt> emprunts = empruntRepository.findAll();
        assertDoesNotThrow(() -> emprunts.forEach(mapper::toEmpruntResponse));
    }

    @Test
    @DisplayName("DTO Reservation : mapper exécutable hors transaction")
    void dto_reservation_mappable_hors_transaction() {
        List<Reservation> reservations = reservationRepository.findAll();
        assertDoesNotThrow(() -> reservations.forEach(mapper::toReservationResponse));
    }

    @Test
    @DisplayName("Amende (entité) : sérialisable hors transaction")
    void amende_entite_serialisable_hors_transaction() {
        List<Amende> amendes = amendeRepository.findAll();
        assertDoesNotThrow(() -> objectMapper.writeValueAsString(amendes));
    }

    @Test
    @DisplayName("Paiement (entité) : sérialisable hors transaction")
    void paiement_entite_serialisable_hors_transaction() {
        List<Paiement> paiements = paiementRepository.findAll();
        assertDoesNotThrow(() -> objectMapper.writeValueAsString(paiements));
    }

    @Test
    @DisplayName("Abonnement (entité) : sérialisable hors transaction")
    void abonnement_entite_serialisable_hors_transaction() {
        List<Abonnement> abonnements = abonnementRepository.findAll();
        assertDoesNotThrow(() -> objectMapper.writeValueAsString(abonnements));
    }

    @Test
    @DisplayName("Exemplaire (entité) : sérialisable hors transaction")
    void exemplaire_entite_serialisable_hors_transaction() {
        List<Exemplaire> exemplaires = exemplaireRepository.findAll();
        assertDoesNotThrow(() -> objectMapper.writeValueAsString(exemplaires));
    }

    @Test
    @DisplayName("Utilisateur (entité) : sérialisable hors transaction, sans mot de passe")
    void utilisateur_entite_serialisable_hors_transaction() {
        List<Utilisateur> utilisateurs = utilisateurRepository.findAll();
        assertDoesNotThrow(() -> objectMapper.writeValueAsString(utilisateurs));
        assertDoesNotThrow(() -> {
            String json = objectMapper.writeValueAsString(utilisateurs);
            assertTrue(!json.contains("motDePasse") && !json.contains("hash-factice"),
                    "Le mot de passe ne doit jamais apparaître dans le JSON");
        });
    }

    @Test
    @DisplayName("Livre (entité) : sérialisable hors transaction (aucune relation lazy)")
    void livre_entite_serialisable_hors_transaction() {
        List<Livre> livres = livreRepository.findByActifTrue();
        assertDoesNotThrow(() -> objectMapper.writeValueAsString(livres));
    }

    @Test
    @DisplayName("Notification (entité) : sérialisable hors transaction")
    void notification_entite_serialisable_hors_transaction() {
        List<Notification> notifications = notificationRepository.findByUtilisateurId(utilisateurId);
        assertDoesNotThrow(() -> objectMapper.writeValueAsString(notifications));
    }

    @Test
    @DisplayName("Historique : DTO sérialisable hors transaction — graphe minimal utilisateur+livre")
    void historique_dto_serialisable_hors_transaction() {
        // Aligné sur la production : GET /historique renvoie HistoriqueResponse
        // (DTO plat), plus jamais l'entité. Le graphe du repository est donc
        // réduit à {"utilisateur", "livre"} — les deux seules associations dont
        // le Mapper lit un CHAMP (nom/prénom, titre). emprunt et reservation ne
        // sont lus que via getId(), ce qui n'émet aucun SELECT.
        //
        // Classe NON @Transactional + open-in-view=false : si un champ non
        // pré-chargé est lu, le test échoue immédiatement sur
        // LazyInitializationException au lieu de passer silencieusement.
        assertDoesNotThrow(() -> {
            List<HistoriqueResponse> dtos = historiqueRepository
                    .findByUtilisateurIdOrderByDateMouvementDesc(utilisateurId)
                    .stream()
                    .map(mapper::toHistoriqueResponse)
                    .toList();
            objectMapper.writeValueAsString(dtos);
        });
    }

    @Test
    @DisplayName("Historique : le graphe trimé n'émet plus de jointure vers emprunt/réservation")
    void historique_graphe_minimal_sans_jointure_superflue() {
        // Garde-fou de la décision §6.1 du rapport P2.2 : on vérifie le SQL
        // RÉELLEMENT émis, pas l'intention. Le graphe complet (9 chemins)
        // produisait 2 jointures utiles + 5 inutiles sur un endpoint volumineux.
        // SqlCapture est vidé dans @BeforeEach : la liste ne contient que le SQL
        // de ce test (le seed, lui, s'exécute avant le reset).
        SqlCapture.reset();
        historiqueRepository.findByUtilisateurIdOrderByDateMouvementDesc(utilisateurId);
        List<String> sqls = SqlCapture.statements();

        assertEquals(1, sqls.size(), "1 requête attendue, trouvé " + sqls.size());
        String sql = sqls.get(0).toLowerCase();

        // Les deux jointures nécessaires au DTO sont bien là...
        assertTrue(sql.contains("join utilisateur"),
                "utilisateur (nom/prénom) doit rester pré-chargé : " + sql);
        assertTrue(sql.contains("join livre"),
                "livre (titre) doit rester pré-chargé : " + sql);

        // ...et les cinq jointures devenues inutiles ne reviennent pas.
        // (On cherche « join <table> » et non la table seule : les colonnes FK
        //  emprunt_id / reservation_id de historique restent légitimes.)
        assertTrue(!sql.contains("join emprunt"),
                "jointure emprunt inutile depuis le passage au DTO : " + sql);
        assertTrue(!sql.contains("join reservation"),
                "jointure reservation inutile depuis le passage au DTO : " + sql);
        assertTrue(!sql.contains("join exemplaire"),
                "jointure exemplaire inutile depuis le passage au DTO : " + sql);

        // Filet de sécurité générique : exactement 2 jointures, quelle que soit
        // la table ajoutée demain au graphe (via une nouvelle association).
        int jointures = sql.split(" join ", -1).length - 1;
        assertEquals(2, jointures,
                "le graphe doit rester à 2 jointures (utilisateur + livre), trouvé "
                        + jointures + " : " + sql);
    }

    // ─────────────────────────────────────────────────────────────
    // 3) Filtres par enum (binding correct)
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Historique par type : le paramètre est l'enum, pas une String")
    void historique_filtre_par_type_enum() {
        assertDoesNotThrow(() -> historiqueRepository
                .findByTypeOrderByDateMouvementDesc(Historique.Type.EMPRUNT));
    }

    @Test
    @DisplayName("Notification par type : le paramètre est l'enum, pas une String")
    void notification_filtre_par_type_enum() {
        assertDoesNotThrow(() -> notificationRepository.findByType(Notification.Type.RETARD));
    }

    // ─────────────────────────────────────────────────────────────
    // 4) Pagination (P2.3)
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Page<Emprunt> : pagination SQL (2 emprunts par page sur 2 au total)")
    void page_emprunts_paginee_en_sql() {
        Page<Emprunt> page = empruntRepository.findAll(PageRequest.of(0, PAGE_SIZE));
        assertEquals(PAGE_SIZE, page.getContent().size(), "LIMIT doit s'appliquer côté SQL");
        assertTrue(page.getTotalElements() >= 2);
        assertDoesNotThrow(() -> page.getContent().forEach(mapper::toEmpruntResponse));
    }

    @Test
    @DisplayName("Page<Amende> / Page<Reservation> / Page<Abonnement> : 2 requêtes max")
    void pages_metier_deux_requetes_max() {
        assertTrue(countStatements(() -> amendeRepository.findAll(PageRequest.of(0, PAGE_SIZE))) <= 2);
        assertTrue(countStatements(() -> reservationRepository.findAll(PageRequest.of(0, PAGE_SIZE))) <= 2);
        assertTrue(countStatements(() -> abonnementRepository.findAll(PageRequest.of(0, PAGE_SIZE))) <= 2);
        assertTrue(countStatements(() -> paiementRepository.findAll(PageRequest.of(0, PAGE_SIZE))) <= 2);
        assertTrue(countStatements(() -> historiqueRepository.findAll(PageRequest.of(0, PAGE_SIZE))) <= 2);
        assertTrue(countStatements(() -> exemplaireRepository.findAll(PageRequest.of(0, PAGE_SIZE))) <= 2);
        assertTrue(countStatements(() -> notificationRepository.findAll(PageRequest.of(0, PAGE_SIZE))) <= 2);
    }

    @Test
    @DisplayName("Page<Livre> / Page<Utilisateur> : pagination déjà en place")
    void pages_catalogue_et_utilisateurs() {
        Page<Livre> livres = livreRepository.findByActifTrue(PageRequest.of(0, PAGE_SIZE));
        assertEquals(PAGE_SIZE, livres.getContent().size());
        assertTrue(countStatements(() -> utilisateurRepository.findAll(PageRequest.of(0, PAGE_SIZE))) <= 2);
    }

    // ── P2.3 : variantes filtrées paginées (page + count, jamais de N+1) ──

    @Test
    @DisplayName("Page<Emprunt> filtrées (utilisateur/statut/retard) : 2 requêtes max")
    void pages_emprunts_filtrees_deux_requetes_max() {
        PageRequest p = PageRequest.of(0, PAGE_SIZE);
        assertTrue(countStatements(() -> empruntRepository
                .findByUtilisateurId(utilisateurId, p)) <= 2);
        assertTrue(countStatements(() -> empruntRepository
                .findByUtilisateurIdAndStatut(utilisateurId, Emprunt.Statut.EN_COURS, p)) <= 2);
        assertTrue(countStatements(() -> empruntRepository
                .findByStatutAndDateRetourPrevueBefore(
                        Emprunt.Statut.EN_COURS, LocalDate.now(), p)) <= 2);
    }

    @Test
    @DisplayName("Pages filtrées réservations/amendes/notifications/historique/paiements : 2 requêtes max")
    void pages_filtrees_deux_requetes_max() {
        PageRequest p = PageRequest.of(0, PAGE_SIZE);
        assertTrue(countStatements(() -> reservationRepository
                .findByUtilisateurIdAndStatut(
                        utilisateurId, Reservation.Statut.EN_ATTENTE, p)) <= 2);
        assertTrue(countStatements(() -> amendeRepository
                .findByEmpruntUtilisateurIdAndStatut(
                        utilisateurId, Amende.Statut.EN_ATTENTE, p)) <= 2);
        assertTrue(countStatements(() -> notificationRepository
                .findByUtilisateurIdAndStatut(
                        utilisateurId, Notification.Statut.NON_LU, p)) <= 2);
        assertTrue(countStatements(() -> historiqueRepository
                .findByUtilisateurIdOrderByDateMouvementDesc(utilisateurId, p)) <= 2);
        assertTrue(countStatements(() -> historiqueRepository
                .findByTypeOrderByDateMouvementDesc(Historique.Type.EMPRUNT, p)) <= 2);
        assertTrue(countStatements(() -> paiementRepository
                .findAllByUtilisateurId(utilisateurId, p)) <= 2);
    }

    @Test
    @DisplayName("Page<Emprunt> : LIMIT/OFFSET présents dans le SQL (aucune pagination en mémoire)")
    void pagination_appliquee_dans_le_sql() {
        // Garde-fou : une pagination Hibernate « en mémoire » (tout charger puis
        // tronquer) passerait les tests de nombre de pages, mais serait un
        // désastre en production. On vérifie donc la FORME du SQL émis.
        SqlCapture.reset();
        empruntRepository.findAll(PageRequest.of(0, PAGE_SIZE));
        List<String> sqls = SqlCapture.statements();

        boolean pagineEnSql = sqls.stream().anyMatch(s -> {
            String l = s.toLowerCase();
            return l.contains("from emprunt")
                    && (l.contains("limit") || l.contains("offset") || l.contains("fetch first"));
        });
        assertTrue(pagineEnSql,
                "La requête de page doit porter LIMIT/OFFSET : " + sqls);
    }

    @Test
    @DisplayName("Page<Emprunt> : totalElements/totalPages proviennent du COUNT SQL")
    void page_emprunts_metadonnees_de_pagination() {
        Page<Emprunt> page = empruntRepository.findAll(
                PageRequest.of(0, 1, org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Direction.DESC, "id")));

        assertEquals(1, page.getContent().size(), "LIMIT=1 → 1 seul emprunt matérialisé");
        assertEquals(0, page.getNumber(), "page 0-based");
        assertEquals(1, page.getSize());
        assertTrue(page.isFirst());
        assertTrue(page.getTotalElements() >= 2,
                "le COUNT SQL porte sur toute la table, pas seulement la page");
        // size=1 → totalPages == totalElements (borne supérieure du nombre de pages)
        assertEquals(page.getTotalElements(), page.getTotalPages());
    }

    @Test
    @DisplayName("countByActifTrue : 1 requête COUNT, sans charger les entités")
    void count_livres_actifs() {
        assertSingleQuery("livreRepository.countByActifTrue()",
                () -> livreRepository.countByActifTrue());
    }

    // ─────────────────────────────────────────────────────────────
    // 5) Subtilité JPA documentée : getId() sur un proxy NE charge PAS
    //    la relation, tout autre getter si.
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getXxx().getId() ne déclenche pas de SELECT ; un autre getter lève LazyInitializationException")
    void getId_sur_proxy_ne_declenche_pas_de_requete() {
        Integer empruntId;
        Emprunt detache;
        try (jakarta.persistence.EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            empruntId = em.createQuery(
                    "SELECT e.id FROM Emprunt e ORDER BY e.id", Integer.class)
                    .setMaxResults(1).getSingleResult();
            // Requête SANS entity graph : les relations restent des proxys.
            detache = em.createQuery(
                    "SELECT e FROM Emprunt e WHERE e.id = :id", Emprunt.class)
                    .setParameter("id", empruntId)
                    .getSingleResult();
            em.getTransaction().commit();
        }

        // getId() sur un proxy non initialisé : renvoie la clé sans SELECT
        // (Hibernate intercepte le getter d'identifiant) → permet un DTO « plat »
        // qui n'expose que des IDs de premier niveau avec un graphe minimal.
        assertDoesNotThrow(() -> detache.getExemplaire().getId());
        assertDoesNotThrow(() -> detache.getUtilisateur().getId());

        // En revanche, « traverser » le proxy (proxy → autre relation) exige de
        // l'initialiser : c'est exactement pour cela que les @EntityGraph
        // embarquent les chemins imbriqués (ex: exemplaire.livre).
        org.junit.jupiter.api.Assertions.assertThrows(
                org.hibernate.LazyInitializationException.class,
                () -> detache.getExemplaire().getLivre().getId());

        // Tout autre getter métier force l'initialisation → hors session = exception.
        org.junit.jupiter.api.Assertions.assertThrows(
                org.hibernate.LazyInitializationException.class,
                () -> detache.getExemplaire().getNumExemplaire());
    }
}
