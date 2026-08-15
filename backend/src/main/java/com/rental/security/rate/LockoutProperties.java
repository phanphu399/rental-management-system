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
}
