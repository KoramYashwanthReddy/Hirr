package com.hyrrapp.common.deployment;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Module 51 — Kubernetes Orchestration, Service Discovery & Autoscaling Verification Test.
 *
 * Verifies:
 * 1. Declarative manifest structure, Kustomize bundle, and complete resource definition.
 * 2. High availability Deployment invariants (replicas >= 2, RollingUpdate maxSurge=1, maxUnavailable=0).
 * 3. Workload security context hardening (non-root 10001, drop ALL capabilities, RuntimeDefault seccomp).
 * 4. Decoupled Spring Boot Actuator health probes (Liveness, Readiness, and Startup probes).
 * 5. Graceful termination and preStop draining hooks (terminationGracePeriodSeconds >= 30, preStop sleep).
 * 6. Resource requests, limits, and JVM container ergonomics.
 * 7. HorizontalPodAutoscaler (HPA v2) configuration, multi-metric scaling, and flap-prevention stabilization.
 * 8. PodDisruptionBudget (PDB) minAvailable availability guarantees.
 * 9. NetworkPolicy ingress/egress boundaries and least-privilege egress filtering.
 * 10. ServiceAccount token isolation and non-privileged RBAC.
 * 11. Secret template sanitization and absence of plain-text passwords.
 * 12. Non-negotiable PostgreSQL port 5432 safety guardrail (zero targeting of 5432).
 */
@DisplayName("Module 51: Kubernetes Orchestration, Service Discovery & Autoscaling Test")
class Module51KubernetesOrchestrationTest {

    private static final Path K8S_DIR = Path.of("deploy/k8s").toAbsolutePath().normalize();

    @Nested
    @DisplayName("1. Kubernetes Manifest Completeness & Kustomize Bundle")
    class ManifestStructureTests {

        @Test
        @DisplayName("All core Kubernetes manifests and kustomization.yaml exist and are non-empty")
        void shouldVerifyAllManifestsExist() throws IOException {
            assertTrue(Files.exists(K8S_DIR), "deploy/k8s directory must exist");

            List<String> requiredFiles = List.of(
                    "00-namespace.yaml",
                    "01-serviceaccount-rbac.yaml",
                    "02-configmap.yaml",
                    "03-secret-template.yaml",
                    "04-backend-deployment.yaml",
                    "05-backend-service.yaml",
                    "06-backend-hpa.yaml",
                    "07-backend-pdb.yaml",
                    "08-network-policy.yaml",
                    "09-ingress.yaml",
                    "10-migration-job.yaml",
                    "kustomization.yaml"
            );

            for (String file : requiredFiles) {
                Path filePath = K8S_DIR.resolve(file);
                assertTrue(Files.exists(filePath), "Manifest " + file + " must exist");
                String content = Files.readString(filePath);
                assertThat(content).isNotBlank();
            }
        }
    }

    @Nested
    @DisplayName("2. High Availability Deployment & RollingUpdate Invariants")
    class DeploymentStrategyTests {

        @Test
        @DisplayName("Deployment configures multi-replica high availability and zero-downtime RollingUpdate")
        void shouldVerifyDeploymentStrategy() throws IOException {
            String content = Files.readString(K8S_DIR.resolve("04-backend-deployment.yaml"));

            assertThat(content).contains("kind: Deployment");
            assertThat(content).contains("replicas: 2");
            assertThat(content).contains("type: RollingUpdate");
            assertThat(content).contains("maxSurge: 1");
            assertThat(content).contains("maxUnavailable: 0");
        }

        @Test
        @DisplayName("Workload enforces least-privilege non-root execution and capability drops")
        void shouldVerifyWorkloadSecurityContext() throws IOException {
            String content = Files.readString(K8S_DIR.resolve("04-backend-deployment.yaml"));

            assertThat(content).contains("runAsNonRoot: true");
            assertThat(content).contains("runAsUser: 10001");
            assertThat(content).contains("runAsGroup: 10001");
            assertThat(content).contains("fsGroup: 10001");
            assertThat(content).contains("allowPrivilegeEscalation: false");
            assertThat(content).contains("drop:\n                - ALL");
            assertThat(content).contains("type: RuntimeDefault");
        }
    }

    @Nested
    @DisplayName("3. Health Probes, Startup Probes & Graceful Draining")
    class HealthProbeAndGracefulShutdownTests {

        @Test
        @DisplayName("Deployment configures independent Liveness, Readiness, and Startup probes")
        void shouldVerifyHealthProbes() throws IOException {
            String content = Files.readString(K8S_DIR.resolve("04-backend-deployment.yaml"));

            // Startup probe (allows slow JIT startup without premature restart loops)
            assertThat(content).contains("startupProbe:");
            assertThat(content).contains("path: /actuator/health/liveness");

            // Liveness probe (checks process state, decoupled from DB outages)
            assertThat(content).contains("livenessProbe:");

            // Readiness probe (checks readiness before routing traffic)
            assertThat(content).contains("readinessProbe:");
            assertThat(content).contains("path: /actuator/health/readiness");
        }

        @Test
        @DisplayName("Deployment enforces preStop sleep draining and termination grace period >= 30s")
        void shouldVerifyGracefulShutdown() throws IOException {
            String content = Files.readString(K8S_DIR.resolve("04-backend-deployment.yaml"));

            assertThat(content).contains("preStop:");
            assertThat(content).contains("sleep 15");
            assertThat(content).contains("terminationGracePeriodSeconds: 45");
        }
    }

    @Nested
    @DisplayName("4. Resource Requests, Limits & Horizontal Pod Autoscaler (HPA)")
    class ResourceManagementAndAutoscalingTests {

        @Test
        @DisplayName("Deployment defines explicit CPU and Memory requests and limits")
        void shouldVerifyResourceRequestsAndLimits() throws IOException {
            String content = Files.readString(K8S_DIR.resolve("04-backend-deployment.yaml"));

            assertThat(content).contains("cpu: 500m");
            assertThat(content).contains("memory: 512Mi");
            assertThat(content).contains("cpu: 2000m");
            assertThat(content).contains("memory: 1536Mi");
        }

        @Test
        @DisplayName("HorizontalPodAutoscaler targets Deployment with CPU, Memory, and stabilization windows")
        void shouldVerifyHpaSpecification() throws IOException {
            String content = Files.readString(K8S_DIR.resolve("06-backend-hpa.yaml"));

            assertThat(content).contains("apiVersion: autoscaling/v2");
            assertThat(content).contains("kind: HorizontalPodAutoscaler");
            assertThat(content).contains("name: hirrapp-backend");
            assertThat(content).contains("minReplicas: 2");
            assertThat(content).contains("maxReplicas: 10");
            assertThat(content).contains("averageUtilization: 75"); // CPU target
            assertThat(content).contains("averageUtilization: 80"); // Memory target
            assertThat(content).contains("stabilizationWindowSeconds: 300"); // Flap prevention
        }

        @Test
        @DisplayName("PodDisruptionBudget guarantees minimum available instance during disruptions")
        void shouldVerifyPodDisruptionBudget() throws IOException {
            String content = Files.readString(K8S_DIR.resolve("07-backend-pdb.yaml"));

            assertThat(content).contains("kind: PodDisruptionBudget");
            assertThat(content).contains("minAvailable: 1");
            assertThat(content).contains("app.kubernetes.io/name: hirrapp-backend");
        }
    }

    @Nested
    @DisplayName("5. Network Policies, RBAC & Secret Protection")
    class SecurityAndNetworkIsolationTests {

        @Test
        @DisplayName("NetworkPolicy restricts ingress and allows egress only to DNS, Redis, and Proxy")
        void shouldVerifyNetworkPolicyRules() throws IOException {
            String content = Files.readString(K8S_DIR.resolve("08-network-policy.yaml"));

            assertThat(content).contains("kind: NetworkPolicy");
            assertThat(content).contains("ingress-controller");
            assertThat(content).contains("prometheus");
            assertThat(content).contains("kube-dns");
            assertThat(content).contains("port: 53");
            assertThat(content).contains("port: 6379"); // Redis
            assertThat(content).contains("port: 4750"); // Egress Proxy
        }

        @Test
        @DisplayName("ServiceAccount disables token automounting to prevent API credential leakage")
        void shouldVerifyLeastPrivilegeServiceAccount() throws IOException {
            String content = Files.readString(K8S_DIR.resolve("01-serviceaccount-rbac.yaml"));

            assertThat(content).contains("kind: ServiceAccount");
            assertThat(content).contains("automountServiceAccountToken: false");
        }

        @Test
        @DisplayName("Secret template contains placeholders and does not expose plain-text credentials")
        void shouldVerifySecretTemplateSanitization() throws IOException {
            String content = Files.readString(K8S_DIR.resolve("03-secret-template.yaml"));

            assertThat(content).contains("kind: Secret");
            assertThat(content).contains("CHANGE_ME");
            assertThat(content).doesNotContain("prod-live-secret");
            assertThat(content).doesNotContain("postgres_real_password");
        }
    }

    @Nested
    @DisplayName("6. Non-Negotiable PostgreSQL Port 5432 Safety Gate")
    class DatabasePortSafetyGuardrailTests {

        @Test
        @DisplayName("No Kubernetes manifest in deploy/k8s targets or exposes host port 5432")
        void shouldEnforceNoPort5432InManifests() throws IOException {
            List<Path> manifestFiles = Files.list(K8S_DIR)
                    .filter(p -> p.toString().endsWith(".yaml") || p.toString().endsWith(".yml"))
                    .toList();

            Pattern prohibitedPortPattern = Pattern.compile("(?m)^\\s*(port|containerPort|targetPort):\\s*5432\\s*$");
            Pattern prohibitedUrlPattern = Pattern.compile("5432");

            for (Path manifest : manifestFiles) {
                String content = Files.readString(manifest);

                // ConfigMap specifies isolated port 5433
                if (manifest.getFileName().toString().contains("configmap")) {
                    assertThat(content).contains("DB_PORT: \"5433\"");
                }

                // Verify port 5432 is never mapped as target
                assertThat(prohibitedPortPattern.matcher(content).find())
                        .as("Manifest %s must NOT specify port 5432 (Rule 3.1)", manifest.getFileName())
                        .isFalse();
            }
        }
    }
}
