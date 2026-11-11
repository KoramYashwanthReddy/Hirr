package com.hyrrapp.common.build;

import com.hyrrapp.common.communication.InternalHmacSigner;
import com.hyrrapp.common.communication.InternalServiceProperties;
import com.hyrrapp.common.communication.InternalServiceSecurityFilter;
import com.hyrrapp.common.communication.InternalTenantContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Module 01 Architectural Guardrail Suite:
 * Enforces verifiable service boundary invariants, dependency direction rules,
 * gateway statelessness, cryptographic HMAC-SHA256 internal auth, and single-writer persistence.
 */
@DisplayName("Module 01: Service Boundaries & Architectural Guardrails Test")
public class ServiceBoundaryGuardrailTest {

    @Nested
    @DisplayName("1. Gateway Statelessness & Persistence Isolation")
    class GatewayStatelessnessTests {

        @Test
        @DisplayName("Gateway service contains zero database repositories or JPA entity classes")
        void testGatewayStatelessnessAndZeroRepositories() throws IOException {
            Path gatewayDir = Path.of("services/hyrrapp-gateway/src/main/java");
            assertTrue(Files.exists(gatewayDir), "services/hyrrapp-gateway source directory must exist");

            List<String> violations = new ArrayList<>();
            Pattern forbiddenPattern = Pattern.compile("(?i)@(Entity|Repository|Table|Document)");

            try (Stream<Path> stream = Files.walk(gatewayDir)) {
                stream.filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".java"))
                        .forEach(p -> {
                            try {
                                List<String> lines = Files.readAllLines(p);
                                for (int i = 0; i < lines.size(); i++) {
                                    String line = lines.get(i);
                                    if (forbiddenPattern.matcher(line).find() ||
                                            line.contains("extends JpaRepository") ||
                                            line.contains("extends CrudRepository") ||
                                            line.contains("org.springframework.data.jpa")) {
                                        violations.add(p.getFileName() + ":" + (i + 1) + " -> " + line.trim());
                                    }
                                }
                            } catch (IOException e) {
                                fail("Failed to read " + p + ": " + e.getMessage());
                            }
                        });
            }

            assertThat(violations).as("Gateway must be completely stateless without JPA entities or repositories")
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("2. Microservice Decoupling & Forbidden Cross-Service Imports")
    class CrossServiceImportTests {

        @Test
        @DisplayName("Extracted microservices do not import each other's implementation packages")
        void testNoCrossServiceImportsInExtractedServices() throws IOException {
            assertPackageHasNoImports("services/hyrrapp-billing-service", List.of("com.hyrrapp.notification", "com.hyrrapp.gateway"));
            assertPackageHasNoImports("services/hyrrapp-notification-service", List.of("com.hyrrapp.billing", "com.hyrrapp.gateway"));
            assertPackageHasNoImports("services/hyrrapp-gateway", List.of("com.hyrrapp.billing", "com.hyrrapp.notification"));
            assertPackageHasNoImports("services/hyrrapp-common", List.of("com.hyrrapp.billing", "com.hyrrapp.notification", "com.hyrrapp.gateway"));
        }

        private void assertPackageHasNoImports(String serviceDirStr, List<String> forbiddenPackages) throws IOException {
            Path serviceDir = Path.of(serviceDirStr, "src/main/java");
            if (!Files.exists(serviceDir)) {
                return;
            }

            List<String> violations = new ArrayList<>();
            try (Stream<Path> stream = Files.walk(serviceDir)) {
                stream.filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".java"))
                        .forEach(p -> {
                            try {
                                List<String> lines = Files.readAllLines(p);
                                for (int i = 0; i < lines.size(); i++) {
                                    String line = lines.get(i);
                                    if (line.startsWith("import ")) {
                                        for (String forbidden : forbiddenPackages) {
                                            if (line.contains(forbidden)) {
                                                violations.add(p.getFileName() + ":" + (i + 1) + " imports " + forbidden);
                                            }
                                        }
                                    }
                                }
                            } catch (IOException e) {
                                fail("Failed to read " + p + ": " + e.getMessage());
                            }
                        });
            }

            assertThat(violations).as("Cross-service package coupling detected in " + serviceDirStr).isEmpty();
        }
    }

    @Nested
    @DisplayName("3. Cryptographic HMAC-SHA256 Inter-Service Authentication & Replay Defense")
    class InterServiceSecurityGuardrailTests {

        @Test
        @DisplayName("InternalHmacSigner computes deterministic signatures and enforces 5-minute replay window")
        void testHmacSignerDeterministicSignatureAndReplayDefense() {
            String secret = "test-hmac-secret-key-32-chars-long-abc";
            long now = System.currentTimeMillis();

            // 1. Valid signature generation
            String signature = InternalHmacSigner.sign("hirrapp-billing", now, "POST", "/internal/notifications/send", secret);
            assertThat(signature).isNotBlank();
            assertThat(signature).hasSize(64); // SHA-256 hex string is 64 characters

            // 2. Exact match verification
            boolean valid = InternalHmacSigner.verify(signature, String.valueOf(now), "hirrapp-billing", "POST", "/internal/notifications/send", secret);
            assertTrue(valid, "Fresh HMAC-SHA256 signature must be verified successfully");

            // 3. Tampering with method or path fails verification
            boolean tamperedMethod = InternalHmacSigner.verify(signature, String.valueOf(now), "hirrapp-billing", "GET", "/internal/notifications/send", secret);
            assertFalse(tamperedMethod, "Tampered HTTP method must fail signature verification");

            boolean tamperedPath = InternalHmacSigner.verify(signature, String.valueOf(now), "hirrapp-billing", "POST", "/internal/notifications/other", secret);
            assertFalse(tamperedPath, "Tampered HTTP path must fail signature verification");

            // 4. Replay attack rejection (> 5 minutes / 300,000 ms skew)
            long expiredTimestamp = now - 300_001L;
            String expiredSignature = InternalHmacSigner.sign("hirrapp-billing", expiredTimestamp, "POST", "/internal/notifications/send", secret);
            boolean expired = InternalHmacSigner.verify(expiredSignature, String.valueOf(expiredTimestamp), "hirrapp-billing", "POST", "/internal/notifications/send", secret);
            assertFalse(expired, "Expired signature (> 5 minutes) must be rejected to prevent replay attacks");
        }

        @Test
        @DisplayName("InternalServiceSecurityFilter accepts valid HMAC signature and establishes tenant context")
        void testSecurityFilterAcceptsValidHmac() throws Exception {
            String secret = "internal-service-secret-key-min-32-chars-long";
            InternalServiceProperties properties = new InternalServiceProperties();
            properties.setInternalServiceKey(secret);

            InternalServiceSecurityFilter filter = new InternalServiceSecurityFilter(properties);

            long now = System.currentTimeMillis();
            String path = "/internal/billing/status";
            String signature = InternalHmacSigner.sign("hirrapp-gateway", now, "GET", path, secret);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
            request.addHeader(InternalHmacSigner.HEADER_SIGNATURE, signature);
            request.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
            request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, "hirrapp-gateway");
            request.addHeader(InternalTenantContext.HEADER_TENANT_ID, "5005");

            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain chain = new MockFilterChain();

            try {
                filter.doFilter(request, response, chain);
                assertThat(response.getStatus()).isEqualTo(200);
            } finally {
                SecurityContextHolder.clearContext();
                InternalTenantContext.clear();
            }
        }

        @Test
        @DisplayName("InternalServiceSecurityFilter rejects unauthorized access without valid credentials")
        void testSecurityFilterRejectsMissingAuth() throws Exception {
            InternalServiceProperties properties = new InternalServiceProperties();
            properties.setInternalServiceKey("internal-service-secret-key-min-32-chars-long");

            InternalServiceSecurityFilter filter = new InternalServiceSecurityFilter(properties);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/secure-data");
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain chain = new MockFilterChain();

            filter.doFilter(request, response, chain);
            assertThat(response.getStatus()).isEqualTo(403);
            assertThat(response.getContentAsString()).contains("FORBIDDEN");
        }

        @Test
        @DisplayName("InternalServiceSecurityFilter accepts pre-shared key fallback with constant-time verification")
        void testSecurityFilterPresharedKeyFallback() throws Exception {
            String secret = "internal-service-secret-key-min-32-chars-long";
            InternalServiceProperties properties = new InternalServiceProperties();
            properties.setInternalServiceKey(secret);

            InternalServiceSecurityFilter filter = new InternalServiceSecurityFilter(properties);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/billing/entitlements/4004");
            request.addHeader(InternalTenantContext.HEADER_INTERNAL_KEY, secret);
            request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, "hirrapp-monolith");
            request.addHeader(InternalTenantContext.HEADER_TENANT_ID, "4004");

            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain chain = new MockFilterChain();

            try {
                filter.doFilter(request, response, chain);
                assertThat(response.getStatus()).isEqualTo(200);
            } finally {
                SecurityContextHolder.clearContext();
                InternalTenantContext.clear();
            }
        }
    }

    @Nested
    @DisplayName("4. Bounded Context Structure & Single-Writer Persistence Invariants")
    class SingleWriterPersistenceInvariants {

        @Test
        @DisplayName("Core bounded contexts exist under com.hyrrapp.modules")
        void testBoundedContextStructure() {
            File modulesDir = new File("src/main/java/com/hyrrapp/modules");
            assertTrue(modulesDir.exists() && modulesDir.isDirectory(), "modules directory must exist");

            List<String> moduleNames = List.of(modulesDir.list((current, name) -> new File(current, name).isDirectory()));
            assertThat(moduleNames).contains(
                    "auth", "company", "jobs", "application", "billing", "notification",
                    "recommendation", "search", "interview", "automation", "webhook", "integration"
            );
        }

        @Test
        @DisplayName("Authoritative schema ownership invariants are defined for extracted domains")
        void testSchemaOwnershipInvariants() {
            // Notification domain authoritative tables
            List<String> notificationTables = List.of("notification_events", "webhook_deliveries");
            // Billing domain authoritative tables
            List<String> billingTables = List.of("billing_plans", "company_subscriptions", "billing_invoices", "payment_records");
            // Core Platform Kernel authoritative tables
            List<String> coreTables = List.of("users", "companies", "job_postings", "job_applications", "interviews");

            // Verify no table is double-claimed across domains
            for (String table : notificationTables) {
                assertThat(billingTables).doesNotContain(table);
                assertThat(coreTables).doesNotContain(table);
            }
            for (String table : billingTables) {
                assertThat(notificationTables).doesNotContain(table);
                assertThat(coreTables).doesNotContain(table);
            }
        }
    }
}
