package com.hyrrapp.common.persistence;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.StreamUtils;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

import javax.sql.DataSource;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Objects;

/**
 * Standardized, safe PostgreSQL integration test environment harness.
 *
 * Provides:
 * 1. Opt-in ephemeral Testcontainers PostgreSQL instance when a Docker daemon is available.
 * 2. Explicit external test database resolution via environment variables (TEST_POSTGRES_URL/USER/PASSWORD).
 * 3. Strict fail-closed safety gate preventing accidental connection to developer's host database (HyrrApp).
 * 4. Deterministic migration execution for isolated databases.
 */
public final class PostgresTestEnvironment {

    private static final Logger log = LoggerFactory.getLogger(PostgresTestEnvironment.class);

    private static PostgreSQLContainer<?> containerInstance;
    private static HikariDataSource dataSourceInstance;
    private static JdbcTemplate jdbcTemplateInstance;
    private static Boolean available;
    private static String skipReason;

    private PostgresTestEnvironment() {}

    /**
     * Determines whether an isolated, disposable PostgreSQL database is available.
     * Evaluates Docker availability first, then falls back to explicit test environment variables.
     */
    public static synchronized boolean isAvailable() {
        if (available != null) {
            return available;
        }

        // 1. Check for explicit external test environment variables first
        String envUrl = resolveProperty("TEST_POSTGRES_URL", "test.postgres.url", "WEBHOOK_PG_TEST_URL");
        String envUser = resolveProperty("TEST_POSTGRES_USER", "test.postgres.user", "WEBHOOK_PG_TEST_USER");
        String envPass = resolveProperty("TEST_POSTGRES_PASSWORD", "test.postgres.password", "WEBHOOK_PG_TEST_PASSWORD");

        if (envUrl != null && !envUrl.isBlank() && envUser != null && !envUser.isBlank()) {
            if (isUnsafeHostDatabase(envUrl)) {
                available = false;
                skipReason = "Configured URL targets developer's normal database (HyrrApp on port 5432). " +
                        "Connection blocked by database safety gate.";
                log.warn("PostgresTestEnvironment: {}", skipReason);
                return false;
            }
            try {
                initDataSource(envUrl, envUser, envPass != null ? envPass : "");
                available = true;
                return true;
            } catch (Exception e) {
                available = false;
                skipReason = "Failed to connect to configured external test PostgreSQL instance: " + e.getMessage();
                log.warn("PostgresTestEnvironment: {}", skipReason);
                return false;
            }
        }

        // 2. Check for Docker daemon for Testcontainers
        boolean dockerAvailable = false;
        try {
            dockerAvailable = DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable t) {
            dockerAvailable = false;
        }

        if (dockerAvailable) {
            try {
                log.info("Docker daemon detected. Starting ephemeral PostgreSQL Testcontainer...");
                containerInstance = new PostgreSQLContainer<>("postgres:16-alpine")
                        .withDatabaseName("hyrrapp_ephemeral_test")
                        .withUsername("test_runner")
                        .withPassword("ephemeral_test_secret");
                containerInstance.start();

                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    if (containerInstance != null && containerInstance.isRunning()) {
                        try {
                            containerInstance.stop();
                        } catch (Exception ignored) {}
                    }
                }));

                initDataSource(
                        containerInstance.getJdbcUrl(),
                        containerInstance.getUsername(),
                        containerInstance.getPassword()
                );

                available = true;
                return true;
            } catch (Exception e) {
                available = false;
                skipReason = "Docker detected but failed to start PostgreSQL Testcontainer: " + e.getMessage();
                log.warn("PostgresTestEnvironment: {}", skipReason);
                return false;
            }
        }

        // 3. Neither Docker nor explicit test variables are available - fail closed
        available = false;
        skipReason = "Neither Docker (for Testcontainers) nor explicit TEST_POSTGRES_URL/USER/PASSWORD " +
                "environment variables were provided. The developer's host database on port 5432 is protected " +
                "and will not be contacted.";
        return false;
    }

    /**
     * Checks whether PostgreSQL execution is strictly required (e.g. in CI pipelines).
     * Controlled via POSTGRES_TEST_REQUIRED=true env var or -Dpostgres.test.required=true sysprop.
     */
    public static boolean isRequired() {
        String val = resolveProperty("POSTGRES_TEST_REQUIRED", "postgres.test.required", null);
        return "true".equalsIgnoreCase(val);
    }

    /**
     * Asserts that PostgreSQL is available, or cleanly skips tests.
     * If PostgreSQL is marked as REQUIRED (POSTGRES_TEST_REQUIRED=true), fails the build immediately rather than skipping.
     */
    public static void checkAvailability() {
        if (isRequired() && !isAvailable()) {
            org.junit.jupiter.api.Assertions.fail(
                    "PostgreSQL test execution is REQUIRED (POSTGRES_TEST_REQUIRED=true) but environment is unavailable: "
                            + getSkipReason());
        }
        org.junit.jupiter.api.Assumptions.assumeTrue(isAvailable(), getSkipReason());
    }

    /**
     * Ensures that the baseline db/schema.sql is applied to the isolated database.
     * Uses separator ^^^ matching application.yaml sql.init configuration.
     */
    private static volatile boolean baseSchemaApplied = false;

    public static synchronized void ensureBaseSchema() {
        if (baseSchemaApplied) {
            return;
        }
        if (!isAvailable()) {
            return;
        }
        log.info("PostgresTestEnvironment: Applying authoritative Flyway migrations (classpath:db/migration) to isolated PostgreSQL instance...");
        getJdbcTemplate().execute("SET search_path TO public");
        org.flywaydb.core.Flyway.configure()
                .dataSource(getDataSource())
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load()
                .migrate();
        baseSchemaApplied = true;
        log.info("PostgresTestEnvironment: Authoritative Flyway schema applied successfully.");
    }

    /**
     * Reason why PostgreSQL tests cannot execute in the current environment.
     */
    public static synchronized String getSkipReason() {
        if (available == null) {
            isAvailable();
        }
        return skipReason != null ? skipReason : "PostgreSQL environment not initialized";
    }

    /**
     * Returns the active DataSource for the isolated PostgreSQL instance.
     */
    public static synchronized DataSource getDataSource() {
        if (!isAvailable()) {
            throw new IllegalStateException("PostgreSQL test instance is unavailable: " + getSkipReason());
        }
        return dataSourceInstance;
    }

    /**
     * Returns a JdbcTemplate configured for the isolated PostgreSQL instance.
     */
    public static synchronized JdbcTemplate getJdbcTemplate() {
        if (!isAvailable()) {
            throw new IllegalStateException("PostgreSQL test instance is unavailable: " + getSkipReason());
        }
        if (jdbcTemplateInstance == null) {
            jdbcTemplateInstance = new JdbcTemplate(dataSourceInstance);
        }
        return jdbcTemplateInstance;
    }

    /**
     * Returns the JDBC URL for the isolated PostgreSQL instance.
     */
    public static synchronized String getJdbcUrl() {
        if (!isAvailable()) {
            throw new IllegalStateException("PostgreSQL test instance is unavailable: " + getSkipReason());
        }
        return dataSourceInstance.getJdbcUrl();
    }

    /**
     * Returns the username for the isolated PostgreSQL instance.
     */
    public static synchronized String getUsername() {
        if (!isAvailable()) {
            throw new IllegalStateException("PostgreSQL test instance is unavailable: " + getSkipReason());
        }
        return dataSourceInstance.getUsername();
    }

    /**
     * Returns the password for the isolated PostgreSQL instance.
     */
    public static synchronized String getPassword() {
        if (!isAvailable()) {
            throw new IllegalStateException("PostgreSQL test instance is unavailable: " + getSkipReason());
        }
        return dataSourceInstance.getPassword();
    }

    /**
     * Executes SQL migration scripts located in the classpath against the isolated PostgreSQL instance.
     * Scripts are executed in order.
     */
    public static synchronized void applyMigrationScripts(String... scriptResourcePaths) {
        JdbcTemplate jt = getJdbcTemplate();
        for (String path : scriptResourcePaths) {
            try {
                ClassPathResource resource = new ClassPathResource(path);
                if (!resource.exists()) {
                    throw new IllegalArgumentException("Migration resource not found: " + path);
                }
                String content;
                try (InputStream in = resource.getInputStream()) {
                    content = StreamUtils.copyToString(in, StandardCharsets.UTF_8);
                }

                // If script contains delimiter ^^^, split by delimiter; otherwise execute directly or by statements
                if (content.contains("^^^")) {
                    String[] statements = content.split("\\^\\^\\^");
                    for (String stmt : statements) {
                        String trimmed = stmt.trim();
                        if (!trimmed.isEmpty()) {
                            jt.execute(trimmed);
                        }
                    }
                } else {
                    // Execute whole block (useful for PL/pgSQL DO $$ ... $$ blocks or standard DDL)
                    jt.execute(content);
                }
            } catch (Exception e) {
                throw new RuntimeException("Failed to apply migration script [" + path + "]: " + e.getMessage(), e);
            }
        }
    }

    private static void initDataSource(String url, String username, String password) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setConnectionTimeout(5000);
        config.setAutoCommit(true);

        dataSourceInstance = new HikariDataSource(config);

        // Sanity verify connection
        try (Connection conn = dataSourceInstance.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("SELECT 1");
        } catch (Exception e) {
            dataSourceInstance.close();
            dataSourceInstance = null;
            throw new RuntimeException("PostgreSQL test connection verification failed: " + e.getMessage(), e);
        }
    }

    /**
     * Strictly verifies whether a JDBC URL targets an unsafe host database.
     * 1. Port 5432 on localhost, 127.0.0.1, or [::1] is NEVER allowed for automated tests.
     * 2. The developer's normal database name 'hyrrapp' is NEVER allowed.
     */
    public static boolean isUnsafeHostDatabase(String url) {
        if (url == null) {
            return false;
        }
        String normalized = url.toLowerCase();

        // Prohibit port 5432 on localhost / 127.0.0.1 / [::1]
        if (normalized.contains(":5432") &&
                (normalized.contains("localhost") || normalized.contains("127.0.0.1") || normalized.contains("[::1]"))) {
            return true;
        }

        // Prohibit developer database 'hyrrapp' (e.g. /hyrrapp or /hyrrapp?...)
        if (normalized.matches(".*[/:](hyrrapp)(/|\\?|;|$).*")) {
            return true;
        }

        return false;
    }

    private static String resolveProperty(String envPrimary, String sysPrimary, String envFallback) {
        String val = System.getProperty(sysPrimary);
        if (val != null && !val.isBlank()) return val;

        val = System.getenv(envPrimary);
        if (val != null && !val.isBlank()) return val;

        if (envFallback != null) {
            val = System.getenv(envFallback);
            if (val != null && !val.isBlank()) return val;
        }
        return null;
    }
}
