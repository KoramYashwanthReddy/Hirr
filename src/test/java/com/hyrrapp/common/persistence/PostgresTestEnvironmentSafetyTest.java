package com.hyrrapp.common.persistence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PostgresTestEnvironment Safety Verification Test")
class PostgresTestEnvironmentSafetyTest {

    @Test
    @DisplayName("Safety Rule 1: Localhost on default port 5432 is strictly prohibited")
    void testLocalhostDefaultPortIsProhibited() {
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/HyrrApp"));
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/hyrrapp_test"));
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/test_db"));
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/ephemeral"));
    }

    @Test
    @DisplayName("Safety Rule 2: Loopback IP 127.0.0.1 on port 5432 is strictly prohibited")
    void testLoopbackDefaultPortIsProhibited() {
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://127.0.0.1:5432/any_db"));
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://[::1]:5432/any_db"));
    }

    @Test
    @DisplayName("Safety Rule 3: Developer database name 'hyrrapp' is strictly prohibited across all ports")
    void testDeveloperDatabaseNameIsProhibited() {
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5433/hyrrapp"));
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5433/HyrrApp"));
        assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://10.0.0.5:5432/hyrrapp?ssl=false"));
    }

    @Test
    @DisplayName("Safety Rule 4: Isolated CI database on dedicated test port 5433 is safely accepted")
    void testIsolatedCiPortAndDatabaseIsAllowed() {
        assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5433/hyrrapp_ci_isolated_test"));
        assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://ci-postgres:5432/hyrrapp_ephemeral_test"));
        assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:32778/hyrrapp_testcontainers"));
    }

    @Test
    @DisplayName("Safety Rule 5: Null URL does not trigger unsafe violation")
    void testNullUrlHandling() {
        assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase(null));
    }

    @Test
    @DisplayName("Safety Rule 6: Required flag reflects the active CI or local configuration")
    void testRequiredFlagReflectsConfiguration() {
        String configuredValue = System.getProperty("postgres.test.required");
        if (configuredValue == null) {
            configuredValue = System.getenv("POSTGRES_TEST_REQUIRED");
        }
        assertEquals(Boolean.parseBoolean(configuredValue), PostgresTestEnvironment.isRequired());
    }

    @Test
    @DisplayName("Safety Rule 7: PostgreSQL availability is isolated or fails closed with a clear reason")
    void testAvailabilityOrSkipReasonClarity() {
        if (PostgresTestEnvironment.isAvailable()) {
            assertTrue(PostgresTestEnvironment.getJdbcUrl().startsWith("jdbc:postgresql:"));
            return;
        }

        String skipReason = PostgresTestEnvironment.getSkipReason();
        assertNotNull(skipReason);
        assertFalse(skipReason.isBlank());
        // Verify no internal secret values or passwords leaked into skip reason
        assertFalse(skipReason.contains("ephemeral_test_secret"));
        assertFalse(skipReason.contains("ci_isolated_password_safe"));
        assertTrue(skipReason.contains("developer's host database on port 5432 is protected"));
    }
}
