package com.hyrrapp.modules.billing.module60;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Module 60 — Test Suite 1: Production Configuration, Security & Deployment Certification
 *
 * Verifies that the production deployment profile and container runtime settings
 * satisfy enterprise reliability, data protection, and failure-isolation standards.
 */
@DisplayName("Module 60 — Production Configuration, Security & Deployment Certification")
class ProductionReadinessAndConfigurationCertificationTest {

    @Nested
    @DisplayName("Production Profile Security & DDL Governance")
    class ProductionConfigurationGovernanceTests {

        @Test
        @DisplayName("Production profile enforces hibernate.ddl-auto=validate to prevent destructive schema changes")
        void testProductionDdlGovernance() throws Exception {
            Map<String, Object> prodConfig = loadYamlConfig("application-prod.yaml");
            assertNotNull(prodConfig, "application-prod.yaml must exist");

            Map<String, Object> spring = getNestedMap(prodConfig, "spring");
            assertNotNull(spring, "spring section must be present in application-prod.yaml");

            Map<String, Object> jpa = getNestedMap(spring, "jpa");
            assertNotNull(jpa, "spring.jpa must be present");

            Map<String, Object> hibernate = getNestedMap(jpa, "hibernate");
            assertNotNull(hibernate, "spring.jpa.hibernate must be present");
            assertEquals("validate", hibernate.get("ddl-auto"),
                    "CRITICAL RELEASE INVARIANT: Production profile MUST use 'validate' to prevent schema corruption");

            assertFalse((Boolean) jpa.get("show-sql"),
                    "CRITICAL: show-sql MUST be false in production to prevent query/parameter leakage");
        }

        @Test
        @DisplayName("Production profile disables automatic SQL initialization (mode=never)")
        void testProductionSqlInitMode() throws Exception {
            Map<String, Object> prodConfig = loadYamlConfig("application-prod.yaml");
            Map<String, Object> spring = getNestedMap(prodConfig, "spring");
            Map<String, Object> sql = getNestedMap(spring, "sql");
            Map<String, Object> init = getNestedMap(sql, "init");

            String mode = (String) init.get("mode");
            assertTrue(mode.contains("never"),
                    "CRITICAL: SQL initialization mode must default to 'never' in production");
        }

        @Test
        @DisplayName("HikariCP connection pool settings are bounded and resilient")
        void testHikariConnectionPoolSizing() throws Exception {
            Map<String, Object> prodConfig = loadYamlConfig("application-prod.yaml");
            Map<String, Object> spring = getNestedMap(prodConfig, "spring");
            Map<String, Object> datasource = getNestedMap(spring, "datasource");
            Map<String, Object> hikari = getNestedMap(datasource, "hikari");

            assertNotNull(hikari, "Hikari configuration must be present");
            assertNotNull(hikari.get("maximum-pool-size"), "Max pool size must be explicitly configured");
            assertNotNull(hikari.get("minimum-idle"), "Minimum idle connections must be configured");
            assertNotNull(hikari.get("connection-timeout"), "Connection timeout must be configured to prevent hang");
        }

        @Test
        @DisplayName("Actuator management endpoints are strictly restricted to health, info, metrics with RBAC")
        void testManagementEndpointSecurity() throws Exception {
            Map<String, Object> prodConfig = loadYamlConfig("application-prod.yaml");
            Map<String, Object> management = getNestedMap(prodConfig, "management");
            Map<String, Object> endpoints = getNestedMap(management, "endpoints");
            Map<String, Object> web = getNestedMap(endpoints, "web");
            Map<String, Object> exposure = getNestedMap(web, "exposure");

            assertEquals("health,info,metrics", exposure.get("include"),
                    "CRITICAL: Only health, info, metrics may be exposed via web management");

            Map<String, Object> endpoint = getNestedMap(management, "endpoint");
            Map<String, Object> health = getNestedMap(endpoint, "health");
            assertEquals("when_authorized", health.get("show-details"),
                    "CRITICAL: Health details must only be visible when_authorized");
            assertEquals("ADMIN,SUPER_ADMIN", health.get("roles"),
                    "CRITICAL: Health details must require ADMIN or SUPER_ADMIN role");

            Map<String, Object> probes = getNestedMap(health, "probes");
            assertTrue((Boolean) probes.get("enabled"),
                    "Kubernetes container health probes must be enabled");
        }
    }

    @Nested
    @DisplayName("Secrets Management & Invariant Protection")
    class SecretsManagementTests {

        @Test
        @DisplayName("JWT Secret requires environment variable injection without default fallback")
        void testJwtSecretConfiguration() throws Exception {
            Map<String, Object> prodConfig = loadYamlConfig("application-prod.yaml");
            Map<String, Object> hyrrapp = getNestedMap(prodConfig, "hyrrapp");
            Map<String, Object> jwt = getNestedMap(hyrrapp, "jwt");

            String secret = (String) jwt.get("secret");
            assertNotNull(secret, "JWT secret setting must exist");
            assertEquals("${JWT_SECRET}", secret,
                    "CRITICAL: Production JWT secret MUST require explicit ${JWT_SECRET} injection with no insecure default");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadYamlConfig(String filename) throws Exception {
        ClassPathResource resource = new ClassPathResource(filename);
        try (InputStream is = resource.getInputStream()) {
            Yaml yaml = new Yaml();
            return yaml.load(is);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getNestedMap(Map<String, Object> map, String key) {
        if (map == null) return null;
        Object val = map.get(key);
        return (val instanceof Map) ? (Map<String, Object>) val : null;
    }
}
