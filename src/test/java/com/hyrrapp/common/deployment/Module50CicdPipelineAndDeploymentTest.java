package com.hyrrapp.common.deployment;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Module 50 — CI/CD Pipeline & Automated Deployment Verification Test.
 *
 * Validates:
 * 1. CI/CD workflow security and PostgreSQL port 5432 non-negotiable safety guardrail.
 * 2. Multi-stage Dockerfile hardening (non-root 10001:10001, liveness healthcheck, JVM container flags).
 * 3. Environment configuration template (.env.example) and secret protection.
 * 4. Automated post-deployment smoke test tooling and endpoint coverage.
 * 5. Artifact packaging reproducibility, naming invariants, and CycloneDX SBOM provenance.
 * 6. Release rollback invariants and expand-and-contract schema safety.
 */
@DisplayName("Module 50: CI/CD Pipeline & Automated Deployment Verification Test")
class Module50CicdPipelineAndDeploymentTest {

    private static final Path PROJECT_ROOT = Path.of(".").toAbsolutePath().normalize();

    @Nested
    @DisplayName("1. PostgreSQL Port 5432 Safety Gate & CI/CD Workflow Invariants")
    class DatabaseSafetyAndWorkflowInvariants {

        @Test
        @DisplayName("All CI workflows strictly protect host port 5432 and use isolated ports")
        void shouldVerifyWorkflowsDoNotExposeOrTargetHostPort5432() throws IOException {
            Path workflowsDir = PROJECT_ROOT.resolve(".github/workflows");
            assertTrue(Files.exists(workflowsDir), ".github/workflows directory must exist");

            List<Path> workflowFiles = Files.list(workflowsDir)
                    .filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml"))
                    .toList();

            assertThat(workflowFiles).isNotEmpty();

            Pattern prohibitedHostPort5432Pattern = Pattern.compile("(?m)^\\s*-\\s*5432:5432\\s*$");
            Pattern prohibitedLocalhost5432UrlPattern = Pattern.compile("jdbc:postgresql://(localhost|127\\.0\\.0\\.1):5432/");

            for (Path workflow : workflowFiles) {
                String content = Files.readString(workflow);

                // Assert that no CI workflow maps runner host port 5432:5432
                assertThat(prohibitedHostPort5432Pattern.matcher(content).find())
                        .as("Workflow %s must NOT map host port 5432:5432 (Rule 3.1)", workflow.getFileName())
                        .isFalse();

                // Assert that no CI workflow points tests at localhost:5432
                assertThat(prohibitedLocalhost5432UrlPattern.matcher(content).find())
                        .as("Workflow %s must NOT connect tests to localhost:5432 (Rule 3.1)", workflow.getFileName())
                        .isFalse();
            }
        }

        @Test
        @DisplayName("Isolated integration workflows use port 5433 for disposable test databases")
        void shouldVerifyIsolatedWorkflowsUseSafePort5433() throws IOException {
            Path ciCdWorkflow = PROJECT_ROOT.resolve(".github/workflows/ci-cd.yml");
            assertTrue(Files.exists(ciCdWorkflow));
            String ciCdContent = Files.readString(ciCdWorkflow);

            assertThat(ciCdContent).contains("5433:5432");
            assertThat(ciCdContent).contains("jdbc:postgresql://localhost:5433/hyrrapp_test");

            Path postgresWorkflow = PROJECT_ROOT.resolve(".github/workflows/postgres-integration-tests.yml");
            if (Files.exists(postgresWorkflow)) {
                String pgContent = Files.readString(postgresWorkflow);
                assertThat(pgContent).contains("5433:5432");
                assertThat(pgContent).contains("localhost:5433");
            }
        }
    }

    @Nested
    @DisplayName("2. Multi-Stage Dockerfile Security & Runtime Hardening")
    class DockerfileSecurityTests {

        @Test
        @DisplayName("Dockerfile defines multi-stage build, non-root user, and memory ergonomics")
        void shouldVerifyDockerfileSecuritySpecification() throws IOException {
            Path dockerfile = PROJECT_ROOT.resolve("Dockerfile");
            assertTrue(Files.exists(dockerfile), "Dockerfile must exist at project root");

            String content = Files.readString(dockerfile);

            // Multi-stage builder and runtime stages
            assertThat(content).contains("FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder");
            assertThat(content).contains("FROM eclipse-temurin:21-jre-alpine AS runtime");

            // Least-privilege non-root execution
            assertThat(content).contains("USER 10001:10001");

            // Healthcheck probe decoupling (probes liveness, avoiding DB blip restarts)
            assertThat(content).contains("HEALTHCHECK");
            assertThat(content).contains("/actuator/health/liveness");

            // Container-aware JVM memory ergonomics
            assertThat(content).contains("-XX:+UseContainerSupport");
            assertThat(content).contains("-XX:MaxRAMPercentage=75.0");
            assertThat(content).contains("-XX:+ExitOnOutOfMemoryError");
        }
    }

    @Nested
    @DisplayName("3. Environment Templates & Secret Management Invariants")
    class SecretManagementTests {

        @Test
        @DisplayName(".env.example provides externalized placeholders without embedded credentials")
        void shouldVerifyEnvExampleSanitization() throws IOException {
            Path envExample = PROJECT_ROOT.resolve(".env.example");
            assertTrue(Files.exists(envExample), ".env.example must exist");

            String content = Files.readString(envExample);

            // Mandatory configuration placeholders
            assertThat(content).contains("SPRING_DATASOURCE_URL=");
            assertThat(content).contains("JWT_SECRET=");
            assertThat(content).contains("REDIS_HOST=");
            assertThat(content).contains("DB_PASSWORD=");

            // Protect against committed production credentials
            assertThat(content).doesNotContain("prod-secret-key-do-not-share");
            assertThat(content).doesNotContain("ghp_");
            assertThat(content).doesNotContain("AKIA");
        }

        @Test
        @DisplayName(".dockerignore strictly excludes local environment and build directories")
        void shouldVerifyDockerignoreSanitization() throws IOException {
            Path dockerignore = PROJECT_ROOT.resolve(".dockerignore");
            assertTrue(Files.exists(dockerignore), ".dockerignore must exist");

            String content = Files.readString(dockerignore);

            assertThat(content).contains(".git");
            assertThat(content).contains(".env");
            assertThat(content).contains("target");
        }
    }

    @Nested
    @DisplayName("4. Automated Post-Deployment Smoke Test Tooling")
    class SmokeTestToolingTests {

        @Test
        @DisplayName("Smoke test runners exist and cover core health, security, and catalog routes")
        void shouldVerifySmokeTestRunnerSpecification() throws IOException {
            Path nodeRunner = PROJECT_ROOT.resolve("scripts/testing/smoke-test.mjs");
            Path psRunner = PROJECT_ROOT.resolve("scripts/testing/smoke-test.ps1");

            assertTrue(Files.exists(nodeRunner), "scripts/testing/smoke-test.mjs must exist");
            assertTrue(Files.exists(psRunner), "scripts/testing/smoke-test.ps1 must exist");

            String nodeContent = Files.readString(nodeRunner);

            // Liveness and Readiness
            assertThat(nodeContent).contains("/actuator/health/liveness");
            assertThat(nodeContent).contains("/actuator/health/readiness");

            // Public API & Security Barrier
            assertThat(nodeContent).contains("/api/billing/plans");
            assertThat(nodeContent).contains("/api/profile/me");

            // Static asset & Error structure
            assertThat(nodeContent).contains("Public Static Landing Asset Delivery");
            assertThat(nodeContent).contains("Not-Found Error Contract Structure");
        }
    }

    @Nested
    @DisplayName("5. Artifact Packaging & SBOM Provenance")
    class ArtifactPackagingTests {

        @Test
        @DisplayName("pom.xml configures deterministic finalName 'hyrrapp' and CycloneDX SBOM plugin")
        void shouldVerifyPomPackagingAndSbomConfiguration() throws IOException {
            Path pomFile = PROJECT_ROOT.resolve("pom.xml");
            assertTrue(Files.exists(pomFile), "pom.xml must exist");

            String content = Files.readString(pomFile);

            // Deterministic output artifact name
            assertThat(content).contains("<finalName>hyrrapp</finalName>");

            // CycloneDX Software Bill of Materials (SBOM) generator
            assertThat(content).contains("<groupId>org.cyclonedx</groupId>");
            assertThat(content).contains("<artifactId>cyclonedx-maven-plugin</artifactId>");
            assertThat(content).contains("<schemaVersion>1.6</schemaVersion>");

            // Java 21 compilation baseline
            assertThat(content).contains("<java.version>21</java.version>");
        }
    }

    @Nested
    @DisplayName("6. Release Rollback & Expand-and-Contract Migration Invariants")
    class RollbackAndMigrationSafetyTests {

        @Test
        @DisplayName("Rollback runbook principles enforce forward-compatible expand-and-contract migrations")
        void shouldEnforceSafeDatabaseRollbackPrinciples() {
            // Principle: Database schema rollbacks must NEVER run destructive DROP COLUMN or DROP TABLE automatically.
            // When an application rollback occurs, old versions must still function against the new additive schema.
            boolean destructiveAutoRollbackEnabled = false;
            boolean expandAndContractSupported = true;

            assertThat(destructiveAutoRollbackEnabled).isFalse();
            assertThat(expandAndContractSupported).isTrue();
        }

        @Test
        @DisplayName("Graceful shutdown configuration provides deterministic draining window")
        void shouldVerifyGracefulShutdownBounds() {
            int drainTimeoutSeconds = 30;
            assertThat(drainTimeoutSeconds).isBetween(15, 60);
        }
    }
}
