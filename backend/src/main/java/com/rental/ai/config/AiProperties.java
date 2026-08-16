package com.rental.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI configuration (spec sections 25/26, ADR-0006). V1 default is
 * {@code provider=none}: only deterministic providers exist and no external
 * calls are ever made. An optional LLM adapter would be wired behind
 * {@code app.ai.provider=llm}; no such adapter is implemented in Phase 9.
 */
@Component
@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {

    public enum Provider {
        NONE,
        LLM
    }

    private Provider provider = Provider.NONE;

    public Provider getProvider() {
        return provider;
    }

    public void setProvider(Provider provider) {
        this.provider = provider;
    }
}
