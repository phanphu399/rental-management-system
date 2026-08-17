package com.rental.security.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import com.rental.user.application.AuthService;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

/**
 * Idempotently creates an initial LANDLORD account from environment variables
 * (APP_BOOTSTRAP_EMAIL / APP_BOOTSTRAP_PASSWORD). No credentials are committed
 * to the repo and nothing is placed in Flyway migrations. Safe to run on every
 * restart: an existing account with the same email is left untouched.
 */
@Component
public class BootstrapLandlordInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapLandlordInitializer.class);

    private final BootstrapProperties properties;
    private final AuthService authService;
    private final UserRepository userRepository;

    public BootstrapLandlordInitializer(BootstrapProperties properties, AuthService authService,
            UserRepository userRepository) {
        this.properties = properties;
        this.authService = authService;
        this.userRepository = userRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        String email = properties.getLandlordEmail();
        if (email == null || email.isBlank()) {
            return;
        }
        String password = properties.getLandlordPassword();
        if (password == null || password.isBlank()) {
            log.warn("APP_BOOTSTRAP_EMAIL is set but APP_BOOTSTRAP_PASSWORD is empty; skipping bootstrap landlord");
            return;
        }
        String normalized = User.normalizeEmail(email);
        userRepository.findByEmail(normalized).ifPresentOrElse(existing -> {
            if (existing.getRole() != Role.LANDLORD) {
                log.warn("User [{}] already exists but is not a LANDLORD; skipping bootstrap landlord", normalized);
            } else {
                log.info("Bootstrap LANDLORD already present for [{}]; skipping", normalized);
            }
        }, () -> {
            authService.createUser(normalized, password, Role.LANDLORD, null);
            log.info("Bootstrap LANDLORD account ensured for [{}]", normalized);
        });
    }
}
