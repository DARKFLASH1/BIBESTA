-- ============================================================================
-- BIBESTA — P2.3 : index de pagination (emprunt, reservation, amende,
--                          paiement, abonnement, notification, historique)
-- ============================================================================
-- POURQUOI CE FICHIER EST ICI (et pas dans src/main/resources/db/) :
--   ./Backend/src/main/resources/db/ est monté dans MySQL sur
--   /docker-entrypoint-initdb.d (docker-compose*.yml) et copié par
--   deploy-prod.yml. Or ces scripts MySQL s'exécutent à l'INITIALISATION du
--   volume, AVANT que Hibernate (ddl-auto=update) ne crée les tables :
--   un CREATE INDEX y échouerait (table inexistante) et ferait tomber le
--   conteneur MySQL. Ce fichier est donc un artefact DBA/ops à appliquer
--   APRÈS la création du schéma, quand on passera ddl-auto=validate.
--
-- SOURCE DE VÉRITÉ : les mêmes index sont déclarés en JPA
--   (@Table(indexes = @Index(...))) dans les entités du package
--   com.bibliotheque.bibesta.model. Hibernate les crée automatiquement avec
--   ddl-auto=update (dev, Docker) et create-drop (tests H2). Ce script sert :
--     1. de filet de sécurité pour les bases existantes en ddl-auto=validate ;
--     2. de revue DBA (colonnes/filtres réellement couverts).
--   → Toute évolution doit être faite DANS LES DEUX (entités + ce script).
--
-- IDEMPOTENT : réexécutable sans erreur (vérification information_schema).
-- Usage : mysql -u <user> -p <base> < V1__p2_3_indexes_pagination.sql
-- ============================================================================

DELIMITER $$

DROP PROCEDURE IF EXISTS p23_add_index $$
CREATE PROCEDURE p23_add_index(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64),
    IN p_columns VARCHAR(255))
BEGIN
    IF NOT EXISTS (SELECT 1
                   FROM information_schema.statistics
                   WHERE table_schema = DATABASE()
                     AND table_name = p_table
                     AND index_name = p_index) THEN
        SET @ddl = CONCAT('CREATE INDEX ', p_index, ' ON ', p_table, ' (', p_columns, ')');
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END $$

DELIMITER ;

-- ── emprunt ─────────────────────────────────────────────────────────────────
-- utilisateur_id + statut : GET /emprunts?utilisateurId=…[&statut=…]
--   (index composite → couvre aussi le filtre utilisateur_id seul)
CALL p23_add_index('emprunt', 'idx_emprunt_utilisateur_statut',     'utilisateur_id, statut');
-- statut seul : GET /emprunts?statut=… + COUNT du tableau de bord
CALL p23_add_index('emprunt', 'idx_emprunt_statut',                 'statut');
-- écran « retards » (findByStatutAndDateRetourPrevueBefore)
CALL p23_add_index('emprunt', 'idx_emprunt_statut_retour_prevue',   'statut, dateRetourPrevue');
-- contrôle de disponibilité d'un exemplaire (existsByExemplaireIdAndStatut)
CALL p23_add_index('emprunt', 'idx_emprunt_exemplaire_statut',      'exemplaire_id, statut');
-- tri par défaut de la liste paginée
CALL p23_add_index('emprunt', 'idx_emprunt_date_debut',             'dateDebut');

-- ── reservation ─────────────────────────────────────────────────────────────
CALL p23_add_index('reservation', 'idx_reservation_utilisateur_statut',  'utilisateur_id, statut');
-- file d'attente FIFO d'un livre (livre_id, statut, dateReservation)
CALL p23_add_index('reservation', 'idx_reservation_livre_statut_date',   'livre_id, statut, dateReservation');
CALL p23_add_index('reservation', 'idx_reservation_statut',              'statut');

-- ── amende ──────────────────────────────────────────────────────────────────
-- NB : amende n'a PAS de colonne utilisateur_id ; le filtre « amendes d'un
-- utilisateur » passe par emprunt.utilisateur_id → idx_emprunt_utilisateur_statut.
-- emprunt_id est déjà indexé par la contrainte UNIQUE (1 amende par emprunt).
CALL p23_add_index('amende', 'idx_amende_statut',        'statut');
CALL p23_add_index('amende', 'idx_amende_date',          'date');

-- ── paiement ────────────────────────────────────────────────────────────────
-- NB : paiement n'a PAS de colonne utilisateur_id ; le filtre utilisateur
-- passe par abonnement.utilisateur_id OU amende→emprunt.utilisateur_id.
CALL p23_add_index('paiement', 'idx_paiement_statut',     'statut');
CALL p23_add_index('paiement', 'idx_paiement_abonnement', 'abonnement_id');
CALL p23_add_index('paiement', 'idx_paiement_amende',     'amende_id');
CALL p23_add_index('paiement', 'idx_paiement_date',       'datePaiement');

-- ── abonnement ──────────────────────────────────────────────────────────────
CALL p23_add_index('abonnement', 'idx_abonnement_utilisateur_statut', 'utilisateur_id, statutPaiement');
CALL p23_add_index('abonnement', 'idx_abonnement_statut',             'statutPaiement');
-- job d'expiration (findByDateFinBefore)
CALL p23_add_index('abonnement', 'idx_abonnement_date_fin',           'dateFin');

-- ── notification ────────────────────────────────────────────────────────────
CALL p23_add_index('notification', 'idx_notification_utilisateur_statut', 'utilisateur_id, statut');
CALL p23_add_index('notification', 'idx_notification_utilisateur_date',   'utilisateur_id, date');
CALL p23_add_index('notification', 'idx_notification_statut',             'statut');

-- ── historique (également paginé en P2.3) ───────────────────────────────────
CALL p23_add_index('historique', 'idx_historique_utilisateur_date', 'utilisateur_id, dateMouvement');
CALL p23_add_index('historique', 'idx_historique_type',             'type');
CALL p23_add_index('historique', 'idx_historique_livre_date',       'livre_id, dateMouvement');

DROP PROCEDURE IF EXISTS p23_add_index;

-- ── Vérification (doit lister tous les idx_*_p2_3 ci-dessus) ────────────────
SELECT table_name, index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS colonnes
FROM information_schema.statistics
WHERE table_schema = DATABASE()
  AND index_name IN (
        'idx_emprunt_utilisateur_statut', 'idx_emprunt_statut',
        'idx_emprunt_statut_retour_prevue', 'idx_emprunt_exemplaire_statut',
        'idx_emprunt_date_debut',
        'idx_reservation_utilisateur_statut', 'idx_reservation_livre_statut_date',
        'idx_reservation_statut',
        'idx_amende_statut', 'idx_amende_date',
        'idx_paiement_statut', 'idx_paiement_abonnement', 'idx_paiement_amende',
        'idx_paiement_date',
        'idx_abonnement_utilisateur_statut', 'idx_abonnement_statut',
        'idx_abonnement_date_fin',
        'idx_notification_utilisateur_statut', 'idx_notification_utilisateur_date',
        'idx_notification_statut',
        'idx_historique_utilisateur_date', 'idx_historique_type',
        'idx_historique_livre_date')
GROUP BY table_name, index_name
ORDER BY table_name, index_name;
