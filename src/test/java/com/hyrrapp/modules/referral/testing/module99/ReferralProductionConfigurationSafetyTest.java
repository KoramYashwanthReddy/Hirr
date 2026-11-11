package com.hyrrapp.modules.referral.testing.module99;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Module 99: Production Configuration Safety & Secret Management Invariant Verification.
 */
@DisplayName("Module 99: Production Configuration Safety & Secret Management Test")
class ReferralProductionConfigurationSafetyTest {

    private final Path baseResourcesPath = Paths.get("src/main/resources");

    @Test
    @DisplayName("Production profile enforces ddl-auto=validate (no destructive hibernate auto-ddl)")
    void testProductionDdlAutoIsValidate() throws Exception {
        Map<String, Object> prodYaml = loadYaml("application-prod.yaml");
        Map<String, Object> spring = getNestedMap(prodYaml, "spring");
        Map<String, Object> jpa = getNestedMap(spring, "jpa");
        Map<String, Object> hibernate = getNestedMap(jpa, "hibernate");

        assertThat(hibernate.get("ddl-auto"))
                .as("Production profile MUST enforce ddl-auto=validate to prevent destructive schema changes")
                .isEqualTo("validate");
    }

    @Test
    @DisplayName("Production profile enforces spring.sql.init.mode=never (prevents schema reset on boot)")
    void testProductionSqlInitModeIsNever() throws Exception {
        Map<String, Object> prodYaml = loadYaml("application-prod.yaml");
        Map<String, Object> spring = getNestedMap(prodYaml, "spring");
        Map<String, Object> sql = getNestedMap(spring, "sql");
        Map<String, Object> init = getNestedMap(sql, "init");

        String initMode = String.valueOf(init.get("mode"));
        assertThat(initMode)
                .as("Production profile MUST default SQL init mode to never")
                .contains("never");
    }

    @Test
    @DisplayName("Application configuration enforces graceful shutdown for financial transaction safety")
    void testGracefulShutdownConfigured() throws Exception {
        Map<String, Object> appYaml = loadYaml("application.yaml");
        Map<String, Object> server = getNestedMap(appYaml, "server");

        assertThat(server.get("shutdown"))
                .as("Server shutdown MUST be graceful to allow ongoing financial transactions to complete")
                .isEqualTo("graceful");
    }

    @Test
    @DisplayName("Management health endpoint restricts sensitive details to authorized ADMIN/SUPER_ADMIN")
    void testHealthEndpointDetailsRestricted() throws Exception {
        Map<String, Object> prodYaml = loadYaml("application-prod.yaml");
        Map<String, Object> management = getNestedMap(prodYaml, "management");
        Map<String, Object> endpoint = getNestedMap(management, "endpoint");
        Map<String, Object> health = getNestedMap(endpoint, "health");

        assertThat(health.get("show-details"))
                .as("Health details must not be exposed publicly in production")
                .isEqualTo("when_authorized");

        assertThat(String.valueOf(health.get("roles")))
                .as("Health details roles must be restricted to ADMIN or SUPER_ADMIN")
                .contains("SUPER_ADMIN");
    }

    @Test
    @DisplayName("Production profile enforces environment variable secret placeholders (zero committed credentials)")
    void testZeroCommittedCredentialsInProdYaml() throws Exception {
        String content = Files.readString(baseResourcesPath.resolve("application-prod.yaml"));

        assertThat(content)
                .as("JWT secret must be injected via environment variable ${JWT_SECRET}")
                .contains("${JWT_SECRET}");

        assertThat(content)
                .as("Razorpay keys must be injected via environment variables")
                .contains("${RAZORPAY_KEY_ID}")
                .contains("${RAZORPAY_KEY_SECRET}");

        assertThat(content)
                .as("Internal service key must be injected via environment variable")
                .contains("${HYRRAPP_INTERNAL_SERVICE_KEY}");
    }

    @Test
    @DisplayName("Production CORS allowed origins do not permit wildcard (*)")
    void testNoWildcardCorsInProduction() throws Exception {
        Map<String, Object> prodYaml = loadYaml("application-prod.yaml");
        Map<String, Object> hyrrapp = getNestedMap(prodYaml, "hyrrapp");
        Map<String, Object> security = getNestedMap(hyrrapp, "security");
        Map<String, Object> cors = getNestedMap(security, "cors");

        String origins = String.valueOf(cors.get("allowed-origins"));
        assertThat(origins)
                .as("CORS allowed origins in production MUST NOT contain wildcard '*")
                .doesNotContain("'*'")
                .doesNotContain("\"*\"");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadYaml(String filename) throws Exception {
        Yaml yaml = new Yaml();
        try (InputStream in = Files.newInputStream(baseResourcesPath.resolve(filename))) {
            return yaml.load(in);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getNestedMap(Map<String, Object> map, String key) {
        assertThat(map).isNotNull();
        Object val = map.get(key);
        assertThat(val)
                .as("Expected nested key '%s' to be present", key)
                .isInstanceOf(Map.class);
        return (Map<String, Object>) val;
    }
}

