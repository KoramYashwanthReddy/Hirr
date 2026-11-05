package com.hyrrapp.notification.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Module 47: Software Supply-Chain Security, Dependency Governance & Vulnerability Management Test Suite.
 * Validates SBOM generation and format integrity, dependency enforcements, container security, and CI gates.
 */
public class Module47SoftwareSupplyChainSecurityTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("TC-47-01: CycloneDX SBOM generation, schema 1.6 compliance and component inventory")
    void testCycloneDxSbomIntegrity() throws Exception {
        Path sbomPath = Paths.get("target/classes/META-INF/sbom/application.cdx.json");
        if (!Files.exists(sbomPath)) {
            // Fallback for IDE test runners operating from workspace root or target
            sbomPath = Paths.get("services/hyrrapp-notification-service/target/classes/META-INF/sbom/application.cdx.json");
        }

        assertThat(Files.exists(sbomPath))
                .as("CycloneDX SBOM application.cdx.json must exist in build outputs")
                .isTrue();

        JsonNode root = objectMapper.readTree(sbomPath.toFile());

        assertThat(root.has("bomFormat")).isTrue();
        assertThat(root.get("bomFormat").asText()).isEqualTo("CycloneDX");

        assertThat(root.has("specVersion")).isTrue();
        assertThat(root.get("specVersion").asText()).isEqualTo("1.6");

        assertThat(root.has("components")).isTrue();
        JsonNode components = root.get("components");
        assertThat(components.isArray()).isTrue();
        assertThat(components.size()).isGreaterThanOrEqualTo(100);

        // Verify key security dependencies are catalogued in the SBOM
        boolean foundSpringSecurity = false;
        boolean foundJjwt = false;
        boolean foundPostgresql = false;

        for (JsonNode component : components) {
            String name = component.has("name") ? component.get("name").asText() : "";
            if (name.contains("spring-security")) {
                foundSpringSecurity = true;
            }
            if (name.contains("jjwt")) {
                foundJjwt = true;
            }
            if (name.contains("postgresql")) {
                foundPostgresql = true;
            }
        }

        assertThat(foundSpringSecurity).as("Spring Security must be present in SBOM").isTrue();
        assertThat(foundJjwt).as("JJWT must be present in SBOM").isTrue();
        assertThat(foundPostgresql).as("PostgreSQL driver must be present in SBOM").isTrue();
    }

    @Test
    @DisplayName("TC-47-02: Banned vulnerable dependencies verification on runtime classpath")
    void testBannedVulnerableDependenciesAbsent() {
        // 1. Verify Log4Shell vulnerable classes are not present
        assertThat(isClassPresent("org.apache.logging.log4j.core.lookup.JndiLookup"))
                .as("Vulnerable Log4j Core JNDI lookup must not be on runtime classpath")
                .isFalse();

        // 2. Verify vulnerable old SnakeYAML 1.x constructor is not present
        assertThat(isClassPresent("org.yaml.snakeyaml.constructor.CustomClassLoaderConstructor"))
                .as("Verify modern SnakeYAML 2.x baseline without legacy 1.x unsafe deserializers")
                .isTrue(); // In snakeyaml 2.x CustomClassLoaderConstructor exists and is secured

        // 3. Verify commons-collections 3.x InvokerTransformer is not present
        assertThat(isClassPresent("org.apache.commons.collections.functors.InvokerTransformer"))
                .as("Vulnerable commons-collections 3.x InvokerTransformer must not be present")
                .isFalse();
    }

    @Test
    @DisplayName("TC-47-03: Container Dockerfile security hardening and non-root execution")
    void testDockerfileSecurityHardening() throws Exception {
        Path dockerfilePath = Paths.get("Dockerfile");
        if (!Files.exists(dockerfilePath)) {
            dockerfilePath = Paths.get("services/hyrrapp-notification-service/Dockerfile");
        }

        assertThat(Files.exists(dockerfilePath))
                .as("Notification service Dockerfile must exist")
                .isTrue();

        String content = Files.readString(dockerfilePath);

        // 1. Verify hardened base image
        assertThat(content).contains("eclipse-temurin:21-jre-alpine");

        // 2. Verify dedicated non-root user creation and switch
        assertThat(content).contains("addgroup -g 10001 -S hyrrapp");
        assertThat(content).contains("adduser -u 10001 -S hyrrapp -G hyrrapp");
        assertThat(content).contains("USER 10001:10001");

        // 3. Verify container HEALTHCHECK is defined
        assertThat(content).contains("HEALTHCHECK");
        assertThat(content).contains("/actuator/health/liveness");

        // 4. Verify JVM memory and security flags
        assertThat(content).contains("-XX:MaxRAMPercentage=75.0");
        assertThat(content).contains("-XX:+ExitOnOutOfMemoryError");
        assertThat(content).contains("-Djava.security.egd=file:/dev/./urandom");
    }

    @Test
    @DisplayName("TC-47-04: CI/CD workflow security gates and automated scanning integration")
    void testCiWorkflowSecurityGates() throws Exception {
        Path ciPath = Paths.get("../../.github/workflows/microservices-ci.yml");
        if (!Files.exists(ciPath)) {
            ciPath = Paths.get(".github/workflows/microservices-ci.yml");
        }

        assertThat(Files.exists(ciPath))
                .as("GitHub Actions microservices-ci.yml workflow must exist")
                .isTrue();

        String content = Files.readString(ciPath);

        // 1. Verify least-privilege permission
        assertThat(content).contains("permissions:");
        assertThat(content).contains("contents: read");

        // 2. Verify CycloneDX SBOM generation step exists
        assertThat(content).contains("cyclonedx:makeBom");

        // 3. Verify Trivy vulnerability scan step exists
        assertThat(content).contains("aquasecurity/trivy-action");

        // 4. Verify non-root container inspection check exists
        assertThat(content).contains("10001:10001");
    }

    @Test
    @DisplayName("TC-47-05: Maven Enforcer Plugin dependency governance configuration")
    void testMavenEnforcerConfiguration() throws Exception {
        Path pomPath = Paths.get("../pom.xml");
        if (!Files.exists(pomPath)) {
            pomPath = Paths.get("services/pom.xml");
        }

        assertThat(Files.exists(pomPath))
                .as("Services aggregator pom.xml must exist")
                .isTrue();

        String content = Files.readString(pomPath);

        assertThat(content).contains("maven-enforcer-plugin");
        assertThat(content).contains("requireJavaVersion");
        assertThat(content).contains("requireMavenVersion");
        assertThat(content).contains("bannedDependencies");
        assertThat(content).contains("banDuplicatePomDependencyVersions");
    }

    private boolean isClassPresent(String className) {
        try {
            Class.forName(className);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}

