package com.rental.security.rate;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Long> {

    long countByEmailAndSuccessFalseAndAttemptedAtAfter(String email, Instant after);

    @Modifying
    @Query("delete from LoginAttempt la where la.email = :email and la.success = false")
    void deleteFailuresFor(@Param("email") String email);

    /** Lazy retention purge of attempt rows older than the given cutoff. */
    long deleteByAttemptedAtBefore(Instant cutoff);
}
