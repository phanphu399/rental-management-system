package com.rental.security.rate;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Login attempt / lockout policy (DB-backed, spec section 19). */
@Component
@ConfigurationProperties(prefix = "app.security.lockout")
public class LockoutProperties {

    private int maxFailures = 5;
    private Duration window = Duration.ofMinutes(15);
    /** How long an attempt row is kept before lazy purge (bounded table growth). */
    private Duration retention = Duration.ofDays(30);

    public int getMaxFailures() {
        return maxFailures;
    }

    public void setMaxFailures(int maxFailures) {
        this.maxFailures = maxFailures;
    }

    public Duration getWindow() {
        return window;
    }

    public void setWindow(Duration window) {
        this.window = window;
    }

    public Duration getRetention() {
        return retention;
    }

    public void setRetention(Duration retention) {
        this.retention = retention;
    }
}
