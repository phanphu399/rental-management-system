package com.rental.demo;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Optional realistic demo dataset (see DemoDataSeeder). Disabled by default. */
@Component
@ConfigurationProperties(prefix = "app.seed")
public class DemoSeedProperties {

    private boolean enabled = false;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}