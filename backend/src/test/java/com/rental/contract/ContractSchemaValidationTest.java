package com.rental.contract;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import com.rental.AbstractIntegrationTest;

/**
 * Phase 3 test requirement: Hibernate ddl-auto=validate passes against a fully
 * migrated fresh database (Flyway V1-V8). This runs a dedicated Spring context
 * with schema validation enabled; if any entity mapping disagrees with the
 * Flyway schema, the context fails to start and the test errors. Shares the
 * static Testcontainers PostgreSQL from AbstractIntegrationTest.
 */
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
class ContractSchemaValidationTest extends AbstractIntegrationTest {

    @Test
    void schemaValidationPassesOnMigratedDatabase() {
        // Context startup is the assertion: ddl-auto=validate would have failed
        // the application context if entities and Flyway schema disagreed.
    }
}
