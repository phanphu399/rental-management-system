package com.rental.security.rate;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import com.rental.AbstractIntegrationTest;

/**
 * Phase 10: verifies the lockout policy binds from the environment-style
 * properties and that a tuned threshold locks earlier than the default. Uses a
 * distinct cached context with overridden app.security.lockout values.
 */
@SpringBootTest(properties = {
        "app.security.lockout.max-failures=2",
        "app.security.lockout.window=5m",
        "app.security.lockout.retention=7d"
})
@Transactional
class LockoutTuningIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    LockoutProperties lockoutProperties;

    @Autowired
    LoginAttemptService loginAttemptService;

    @Test
    void envStylePropertiesAreBound() {
        assertThat(lockoutProperties.getMaxFailures()).isEqualTo(2);
        assertThat(lockoutProperties.getWindow().toMinutes()).isEqualTo(5);
        assertThat(lockoutProperties.getRetention().toDays()).isEqualTo(7);
    }

    @Test
    void tunedMaxFailuresLocksEarlier() {
        loginAttemptService.recordFailure("tuned@example.com");
        assertThat(loginAttemptService.isLocked("tuned@example.com")).isFalse();

        loginAttemptService.recordFailure("tuned@example.com");
        assertThat(loginAttemptService.isLocked("tuned@example.com")).isTrue();
    }
}