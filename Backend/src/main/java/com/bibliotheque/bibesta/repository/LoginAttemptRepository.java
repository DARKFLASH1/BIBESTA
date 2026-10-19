package com.bibliotheque.bibesta.repository;

import com.bibliotheque.bibesta.model.LoginAttempt;
import com.bibliotheque.bibesta.model.LoginAttempt.Scope;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * P2.4.1 — Accès à la table {@code tentative_connexion} (rate limiting login).
 */
@Repository
public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Integer> {

    /** Lecture simple (pas de verrou) : utilisée pour vérifier le blocage. */
    Optional<LoginAttempt> findByPorteeAndCle(Scope portee, String cle);

    /**
     * Lecture VERROUILLÉE (SELECT … FOR UPDATE) : garantit qu'un
     * « lire puis incrémenter » ne perd pas de mise à jour sous concurrence.
     * À n'appeler que dans une transaction active (cf. LoginAttemptService).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM LoginAttempt a WHERE a.portee = :portee AND a.cle = :cle")
    Optional<LoginAttempt> findPourMiseAJour(@Param("portee") Scope portee,
            @Param("cle") String cle);

    /** Réinitialisation après un login réussi (suppression de la clé). */
    @Modifying
    @Query("DELETE FROM LoginAttempt a WHERE a.portee = :portee AND a.cle = :cle")
    int supprimerParPorteeEtCle(@Param("portee") Scope portee, @Param("cle") String cle);

    /**
     * Purge du job planifié : supprime les lignes devenues inutiles
     * ({@code purge_apres} dépassé). Retourne le nombre de lignes supprimées.
     */
    @Modifying
    @Query("DELETE FROM LoginAttempt a WHERE a.purgeApres < :maintenant")
    int supprimerPurgeables(@Param("maintenant") LocalDateTime maintenant);
}
