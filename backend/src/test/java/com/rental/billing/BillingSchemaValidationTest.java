package com.rental.billing;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import com.rental.AbstractIntegrationTest;

/**
 * Phase 5 test requirement: Hibernate ddl-auto=validate passes against a fully
 * migrated fresh database (Flyway V1-V12) -- the billing entities
 * (Invoice, InvoiceLineItem, InvoiceAdjustment, UtilityRate) and their tables
 * must match. Runs a dedicated Spring context; any entity/table mismatch fails
 * context startup. Shares the static Testcontainers PostgreSQL from
 * AbstractIntegrationTest.
 */
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
class BillingSchemaValidationTest extends AbstractIntegrationTest {

    @Test
    void schemaValidationPassesOnMigratedDatabase() {
        // Context startup is the assertion.
    }
}