package com.rental.metering;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import com.rental.AbstractIntegrationTest;

/**
 * Phase 4 test requirement: Hibernate ddl-auto=validate passes against a fully
 * migrated fresh database (Flyway V1-V11). Runs a dedicated Spring context with
 * schema validation enabled; any entity/table mismatch fails context startup.
 * Shares the static Testcontainers PostgreSQL from AbstractIntegrationTest.
 */
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
class MeteringSchemaValidationTest extends AbstractIntegrationTest {

    @Test
    void schemaValidationPassesOnMigratedDatabase() {
        // Context startup is the assertion.
    }
}
