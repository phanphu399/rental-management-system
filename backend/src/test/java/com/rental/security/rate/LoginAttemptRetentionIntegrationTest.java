package com.rental.security.rate;

import static org.assertj.core.api.Assertions.assertThat;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import com.rental.AbstractIntegrationTest;

/**
 * Phase 10: the login write path lazily purges attempt rows older than the
 * configured retention so login_attempt stays bounded without a scheduler.
 */
@Transactional
class LoginAttemptRetentionIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    LoginAttemptService loginAttemptService;

    @Test
    void recordFailurePurgesAttemptsOlderThanRetention() {
        Instant now = Instant.now();
        jdbcTemplate.update("INSERT INTO login_attempt (email, success, attempted_at) VALUES (?, ?, ?)",
                "old@example.com", false, Timestamp.from(now.minus(60, ChronoUnit.DAYS)));
        jdbcTemplate.update("INSERT INTO login_attempt (email, success, attempted_at) VALUES (?, ?, ?)",
                "recent@example.com", false, Timestamp.from(now.minus(1, ChronoUnit.HOURS)));

        loginAttemptService.recordFailure("trigger@example.com");

        Long oldCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM login_attempt WHERE email = ?", Long.class, "old@example.com");
        assertThat(oldCount).isZero();

        Long recentCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM login_attempt WHERE email = ?", Long.class, "recent@example.com");
        assertThat(recentCount).isEqualTo(1L);
    }
}