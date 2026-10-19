-- ============================================================================
-- BIBESTA — P2.4.1 : table de rate limiting / anti-brute-force du login
--                  (tentative_connexion)
-- ============================================================================
-- SOURCE DE VÉRITÉ : l'entité JPA
--   com.bibliotheque.bibesta.model.LoginAttempt
--   (@Table(name = "tentative_connexion", …)).
--   Hibernate crée la table automatiquement en ddl-auto=update (dev, Docker)
--   et create-drop (tests H2). Ce script sert :
--     1. de filet de sécurité pour les bases existantes en ddl-auto=validate ;
--     2. de revue DBA (colonnes / contraintes / index réellement utilisés).
--   → Toute évolution doit être faite DANS LES DEUX (entité + ce script).
--
-- RÈGLE MÉTIER : après 5 échecs consécutifs (paramétrable), la clé
--   (portee=IP ou portee=IDENTIFIANT, cle=valeur) est bloquée 15 min
--   (paramétrable). Un login réussi supprime la ligne (réinitialisation).
--
-- CONCURRENCE : la contrainte UNIQUE (portee, cle) est la clé de voûte.
--   Elle empêche deux INSERT concurrents sur la même clé ; le service retente
--   alors un UPDATE (voir LoginAttemptService#incrementerEnTransaction).
--
-- PURGE : ScheduledTasks (quotidien, 01:00) supprime les lignes dont
--   purge_apres est dépassé. La colonne purge_apres est indexée pour que le
--   DELETE reste bon marché même sous un flot d'attaques.
--
-- IDEMPOTENT : réexécutable sans erreur (CREATE TABLE IF NOT EXISTS).
-- Usage : mysql -u <user> -p <base> < V2__p2_4_tentative_connexion.sql
-- ============================================================================

CREATE TABLE IF NOT EXISTS tentative_connexion (
    id                 INT           NOT NULL AUTO_INCREMENT,
    portee             VARCHAR(20)   NOT NULL,           -- 'IP' | 'IDENTIFIANT'
    cle                VARCHAR(255)  NOT NULL,           -- IP ou identifiant (minuscules)
    echecs             INT           NOT NULL DEFAULT 0, -- échecs consécutifs
    derniere_tentative DATETIME(6)   NOT NULL,           -- fenêtre glissante
    bloque_jusqua      DATETIME(6)   NULL,               -- NULL = non bloqué
    purge_apres        DATETIME(6)   NOT NULL,           -- purge par le job
    PRIMARY KEY (id),
    UNIQUE KEY uk_tentative_connexion_portee_cle (portee, cle),
    KEY idx_tentative_connexion_purge (purge_apres)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ── Vérification (doit lister la table + ses deux index) ────────────────────
SELECT table_name, index_name,
       GROUP_CONCAT(column_name ORDER BY seq_in_index) AS colonnes,
       non_unique
FROM information_schema.statistics
WHERE table_schema = DATABASE()
  AND table_name = 'tentative_connexion'
GROUP BY table_name, index_name, non_unique
ORDER BY index_name;
