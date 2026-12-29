-- ============================================================
-- BIBESTA — Données de démonstration (profil demo, H2 en mémoire)
-- ============================================================
-- Mot de passe de TOUS les comptes de démo : demo
-- Hash BCrypt : $2y$10$GNBgC5hCqDExm2Yi.EgTluqi2JW9vLibJzjLjDcK.IfrCLGbhWHrO
-- Les dates sont relatives à CURRENT_DATE pour que la démo reste "vivante".

-- ------------------------------------------------------------
-- Utilisateurs (id 1..5)
-- ------------------------------------------------------------
INSERT INTO utilisateur (id, nom, prenom, date_naissance, sexe, email, identifiant, contact, mot_de_passe, role, statut) VALUES
(1, 'Lecteur', 'Demo',  '2000-01-01', 'M', 'demo@bibesta.cd',    'demo',    NULL, '$2y$10$GNBgC5hCqDExm2Yi.EgTluqi2JW9vLibJzjLjDcK.IfrCLGbhWHrO', 'ETUDIANT',       'ACTIF'),
(2, 'Admin',   'Demo',  '1990-01-01', 'F', 'admin@bibesta.cd',   'admin',   NULL, '$2y$10$GNBgC5hCqDExm2Yi.EgTluqi2JW9vLibJzjLjDcK.IfrCLGbhWHrO', 'BIBLIOTHECAIRE', 'ACTIF'),
(3, 'Mbuyi',   'Grâce', '2001-05-12', 'F', 'grace@bibesta.cd',   'grace',   NULL, '$2y$10$GNBgC5hCqDExm2Yi.EgTluqi2JW9vLibJzjLjDcK.IfrCLGbhWHrO', 'ETUDIANT',       'ACTIF'),
(4, 'Ilunga',  'Patrick','1985-09-23','M', 'patrick@bibesta.cd', 'patrick', NULL, '$2y$10$GNBgC5hCqDExm2Yi.EgTluqi2JW9vLibJzjLjDcK.IfrCLGbhWHrO', 'ENSEIGNANT',     'ACTIF'),
(5, 'Nkulu',   'Sarah', '1998-03-08', 'F', 'sarah@bibesta.cd',   'sarah',   NULL, '$2y$10$GNBgC5hCqDExm2Yi.EgTluqi2JW9vLibJzjLjDcK.IfrCLGbhWHrO', 'PUBLIC',         'ACTIF');

-- ------------------------------------------------------------
-- Catalogue (18 livres)
-- ------------------------------------------------------------
INSERT INTO livre (id, titre, auteur, edition, isbn, categorie, langue, annee_publication, genre, nombre_pages, actif) VALUES
(1,  'L''Étranger', 'Albert Camus', 'Gallimard', '978-2070360024', 'Roman', 'Français', 1942, 'Philosophique', 192, true),
(2,  'Une si longue lettre', 'Mariama Bâ', 'NEAS', '978-2723610490', 'Roman', 'Français', 1979, 'Contemporain', 176, true),
(3,  'Things Fall Apart', 'Chinua Achebe', 'Heinemann', '978-0435905262', 'Roman', 'Anglais', 1958, 'Classique', 209, true),
(4,  'Le Petit Prince', 'Antoine de Saint-Exupéry', 'Gallimard', '978-2070612758', 'Jeunesse', 'Français', 1943, 'Fable', 96, true),
(5,  'Sunjata', 'Tradition mandingue', 'Nouvelles Éditions Africaines', '978-2723606981', 'Épopée', 'Français', 1995, 'Oralité', 180, true),
(6,  'Le Pauvre Christ de Bomba', 'Mongo Beti', 'Présence Africaine', '978-2708705623', 'Roman', 'Français', 1956, 'Satire', 320, true),
(7,  'Une saison au Congo', 'Aimé Césaire', 'Seuil', '978-2020045084', 'Théâtre', 'Français', 1966, 'Politique', 128, true),
(8,  'Cahier d''un retour au pays natal', 'Aimé Césaire', 'Présence Africaine', '978-2708700154', 'Poésie', 'Français', 1939, 'Engagement', 112, true),
(9,  'L''Enfant noir', 'Camara Laye', 'Plon', '978-2259000319', 'Roman', 'Français', 1953, 'Autobiographie', 224, true),
(10, 'Americanah', 'Chimamanda Ngozi Adichie', 'Gallimard', '978-2070466780', 'Roman', 'Anglais', 2013, 'Contemporain', 544, true),
(11, 'Half of a Yellow Sun', 'Chimamanda Ngozi Adichie', 'Knopf', '978-1400095209', 'Roman', 'Anglais', 2006, 'Historique', 560, true),
(12, 'Les Bouts de bois de Dieu', 'Sembène Ousmane', 'Pocket', '978-2266192656', 'Roman', 'Français', 1960, 'Social', 384, true),
(13, 'Le Devoir de violence', 'Yambo Ouologuem', 'Seuil', '978-2020316016', 'Roman', 'Français', 1968, 'Historique', 208, true),
(14, 'Allah n''est pas obligé', 'Ahmadou Kourouma', 'Seuil', '978-2020823460', 'Roman', 'Français', 2000, 'Guerre', 240, true),
(15, 'En attendant Godot', 'Samuel Beckett', 'Minuit', '978-2707300149', 'Théâtre', 'Français', 1952, 'Absurde', 144, true),
(16, 'L''Afrique noire précoloniale', 'Cheikh Anta Diop', 'Présence Africaine', '978-2708703988', 'Histoire', 'Français', 1960, 'Essai', 256, true),
(17, 'Harry Potter à l''école des sorciers', 'J. K. Rowling', 'Gallimard', '978-2070518426', 'Jeunesse', 'Français', 1997, 'Fantastique', 320, true),
(18, 'Clean Code', 'Robert C. Martin', 'Prentice Hall', '978-0132350884', 'Informatique', 'Anglais', 2008, 'Technique', 464, true);

-- ------------------------------------------------------------
-- Exemplaires (2 par livre : ids 1..36, id impair = livre n)
-- num_exemplaire EX-001..EX-036 ; le livre n a les exemplaires 2n-1 et 2n
-- ------------------------------------------------------------
INSERT INTO exemplaire (id, num_exemplaire, etat_physique, statut_disponibilite, livre_id) VALUES
(1,  'EX-001', 'BON_ETAT', 'DISPONIBLE', 1),
(2,  'EX-002', 'BON_ETAT', 'EMPRUNTE',   1),
(3,  'EX-003', 'BON_ETAT', 'DISPONIBLE', 2),
(4,  'EX-004', 'BON_ETAT', 'EMPRUNTE',   2),
(5,  'EX-005', 'USAGE',    'DISPONIBLE', 3),
(6,  'EX-006', 'BON_ETAT', 'DISPONIBLE', 3),
(7,  'EX-007', 'BON_ETAT', 'DISPONIBLE', 4),
(8,  'EX-008', 'BON_ETAT', 'DISPONIBLE', 4),
(9,  'EX-009', 'BON_ETAT', 'DISPONIBLE', 5),
(10, 'EX-010', 'USAGE',    'DISPONIBLE', 5),
(11, 'EX-011', 'BON_ETAT', 'DISPONIBLE', 6),
(12, 'EX-012', 'BON_ETAT', 'DISPONIBLE', 6),
(13, 'EX-013', 'BON_ETAT', 'DISPONIBLE', 7),
(14, 'EX-014', 'USAGE',    'DISPONIBLE', 7),
(15, 'EX-015', 'BON_ETAT', 'DISPONIBLE', 8),
(16, 'EX-016', 'BON_ETAT', 'DISPONIBLE', 8),
(17, 'EX-017', 'BON_ETAT', 'DISPONIBLE', 9),
(18, 'EX-018', 'BON_ETAT', 'DISPONIBLE', 9),
(19, 'EX-019', 'BON_ETAT', 'DISPONIBLE', 10),
(20, 'EX-020', 'USAGE',    'DISPONIBLE', 10),
(21, 'EX-021', 'BON_ETAT', 'DISPONIBLE', 11),
(22, 'EX-022', 'BON_ETAT', 'DISPONIBLE', 11),
(23, 'EX-023', 'BON_ETAT', 'DISPONIBLE', 12),
(24, 'EX-024', 'ENDOMMAGE', 'EN_REPARATION', 12),
(25, 'EX-025', 'BON_ETAT', 'DISPONIBLE', 13),
(26, 'EX-026', 'BON_ETAT', 'DISPONIBLE', 13),
(27, 'EX-027', 'BON_ETAT', 'DISPONIBLE', 14),
(28, 'EX-028', 'BON_ETAT', 'DISPONIBLE', 14),
(29, 'EX-029', 'BON_ETAT', 'DISPONIBLE', 15),
(30, 'EX-030', 'USAGE',    'DISPONIBLE', 15),
(31, 'EX-031', 'BON_ETAT', 'DISPONIBLE', 16),
(32, 'EX-032', 'BON_ETAT', 'DISPONIBLE', 16),
(33, 'EX-033', 'BON_ETAT', 'DISPONIBLE', 17),
(34, 'EX-034', 'BON_ETAT', 'DISPONIBLE', 17),
(35, 'EX-035', 'BON_ETAT', 'DISPONIBLE', 18),
(36, 'EX-036', 'BON_ETAT', 'DISPONIBLE', 18);

-- ------------------------------------------------------------
-- Emprunts (dates relatives à aujourd'hui)
-- ------------------------------------------------------------
INSERT INTO emprunt (id, date_debut, date_retour_prevue, date_retour_reelle, statut, utilisateur_id, exemplaire_id) VALUES
-- Grâce : emprunt en retard non rendu → amende
(1, DATEADD('DAY', -25, CURRENT_DATE), DATEADD('DAY', -10, CURRENT_DATE), NULL, 'EN_RETARD', 3, 2),
-- Demo (compte public) : emprunt en cours
(2, DATEADD('DAY', -5, CURRENT_DATE),  DATEADD('DAY', 9, CURRENT_DATE),  NULL, 'EN_COURS', 1, 4),
-- Demo : emprunt déjà retourné
(3, DATEADD('DAY', -30, CURRENT_DATE), DATEADD('DAY', -16, CURRENT_DATE), DATEADD('DAY', -18, CURRENT_DATE), 'RETOURNE', 1, 8);

-- ------------------------------------------------------------
-- Amendes
-- ------------------------------------------------------------
INSERT INTO amende (id, montant, raison, date, statut, emprunt_id) VALUES
(1, 500.00, 'Retard de 10 jours sur le livre L''Étranger', CURRENT_DATE, 'EN_ATTENTE', 1);

-- ------------------------------------------------------------
-- Réservations
-- ------------------------------------------------------------
INSERT INTO reservation (id, date_reservation, date_confirmation, statut, utilisateur_id, livre_id) VALUES
(1, DATEADD('DAY', -2, CURRENT_DATE), NULL, 'EN_ATTENTE', 1, 3),
(2, DATEADD('DAY', -1, CURRENT_DATE), CURRENT_DATE, 'CONFIRMEE', 3, 1);

-- ------------------------------------------------------------
-- Abonnements
-- ------------------------------------------------------------
INSERT INTO abonnement (id, type, date_debut, date_fin, statut_paiement, montant, utilisateur_id) VALUES
(1, 'MENSUEL',      DATEADD('DAY', -10, CURRENT_DATE),  DATEADD('DAY', 20, CURRENT_DATE),   'PAYE',        5000.00,  1),
(2, 'ANNUEL',       DATEADD('DAY', -100, CURRENT_DATE), DATEADD('DAY', 265, CURRENT_DATE),  'PAYE',        25000.00, 3),
(3, 'TRIMESTRIEL',  DATEADD('DAY', -5, CURRENT_DATE),   DATEADD('DAY', 85, CURRENT_DATE),   'EN_ATTENTE',  8000.00,  4);

-- ------------------------------------------------------------
-- Paiements
-- ------------------------------------------------------------
INSERT INTO paiement (id, montant, date_paiement, methode_paiement, statut, abonnement_id, amende_id) VALUES
(1, 5000.00,  DATEADD('DAY', -10, CURRENT_DATE),  'MOBILE_MONEY',   'EFFECTUE', 1, NULL),
(2, 25000.00, DATEADD('DAY', -100, CURRENT_DATE), 'CARTE_BANCAIRE', 'EFFECTUE', 2, NULL);

-- ------------------------------------------------------------
-- Notifications
-- ------------------------------------------------------------
INSERT INTO notification (id, type, contenu, date, statut, utilisateur_id) VALUES
(1, 'EMPRUNT',     'Votre emprunt de « Une si longue lettre » est confirmé. Retour prévu le ' || DATEADD('DAY', 9, CURRENT_DATE) || '.', DATEADD('DAY', -5, CURRENT_DATE), 'LU',     1),
(2, 'RESERVATION', 'Votre réservation de « Things Fall Apart » a bien été enregistrée.', DATEADD('DAY', -2, CURRENT_DATE), 'NON_LU', 1),
(3, 'RETARD',      'Votre emprunt de « L''Étranger » est en retard. Merci de le retourner au plus vite.', CURRENT_DATE, 'NON_LU', 3),
(4, 'AMENDE',      'Une amende de 500,00 FC a été générée pour le retard de « L''Étranger ».', CURRENT_DATE, 'NON_LU', 3);

-- ------------------------------------------------------------
-- Historique des mouvements
-- ------------------------------------------------------------
INSERT INTO historique (id, date_mouvement, type, description, utilisateur_id, emprunt_id, livre_id, reservation_id) VALUES
(1, DATEADD('DAY', -25, CURRENT_DATE), 'EMPRUNT',      'Emprunt de « L''Étranger » par Grâce Mbuyi', 3, 1, 1, NULL),
(2, DATEADD('DAY', -30, CURRENT_DATE), 'EMPRUNT',      'Emprunt du « Petit Prince » par Demo Lecteur', 1, 3, 4, NULL),
(3, DATEADD('DAY', -18, CURRENT_DATE), 'RETOUR',       'Retour du « Petit Prince »', 1, 3, 4, NULL),
(4, DATEADD('DAY', -10, CURRENT_DATE), 'PAIEMENT',     'Paiement de l''abonnement MENSUEL (5000,00 FC)', 1, NULL, NULL, NULL),
(5, DATEADD('DAY', -5, CURRENT_DATE),  'EMPRUNT',      'Emprunt de « Une si longue lettre » par Demo Lecteur', 1, 2, 2, NULL),
(6, DATEADD('DAY', -2, CURRENT_DATE),  'RESERVATION',  'Réservation de « Things Fall Apart »', 1, NULL, 3, 1);

-- ------------------------------------------------------------
-- Réaligner les séquences d'auto-incrément après les ids explicites
-- (pour que les créations via l'API ne collisionnent pas)
-- ------------------------------------------------------------
ALTER TABLE utilisateur  ALTER COLUMN id RESTART WITH 100;
ALTER TABLE livre        ALTER COLUMN id RESTART WITH 100;
ALTER TABLE exemplaire   ALTER COLUMN id RESTART WITH 100;
ALTER TABLE emprunt      ALTER COLUMN id RESTART WITH 100;
ALTER TABLE amende       ALTER COLUMN id RESTART WITH 100;
ALTER TABLE reservation  ALTER COLUMN id RESTART WITH 100;
ALTER TABLE abonnement   ALTER COLUMN id RESTART WITH 100;
ALTER TABLE paiement     ALTER COLUMN id RESTART WITH 100;
ALTER TABLE notification ALTER COLUMN id RESTART WITH 100;
ALTER TABLE historique   ALTER COLUMN id RESTART WITH 100;
