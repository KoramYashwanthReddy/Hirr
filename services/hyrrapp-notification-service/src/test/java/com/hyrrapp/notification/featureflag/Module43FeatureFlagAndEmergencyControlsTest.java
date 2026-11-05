package com.hyrrapp.notification.featureflag;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.NotificationServiceApplication;
import com.hyrrapp.notification.decision.NotificationChannelSelector;
import com.hyrrapp.notification.decision.NotificationDecisionRequest;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.featureflag.dto.*;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 43: Feature Flags, Progressive Delivery, Tenant-Safe Rollouts & Emergency Controls Test Suite.
 */
@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
public class Module43FeatureFlagAndEmergencyControlsTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private NotificationFeatureFlagService featureFlagService;

    @Autowired
    private NotificationFeatureFlagRepository flagRepository;

    @Autowired
    private NotificationTenantOverrideRepository overrideRepository;

    @Autowired
    private NotificationFeatureFlagAuditRepository auditRepository;

    @Autowired
    private NotificationChannelSelector channelSelector;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;
    private String superAdminToken;
    private String candidateToken;

    private final Long tenant10 = 10L;
    private final Long tenant20 = 20L;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String testSecret = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";
        byte[] keyBytes = testSecret.getBytes(StandardCharsets.UTF_8);
        SecretKey key = Keys.hmacShaKeyFor(keyBytes);

        superAdminToken = "Bearer " + Jwts.builder()
                .subject("superadmin@hyrrapp.internal")
                .claim("userId", 999L)
                .claim("email", "superadmin@hyrrapp.internal")
                .claim("role", "SUPER_ADMIN")
                .claim("companyId", 1L)
                .issuer("hyrrapp-identity-service")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(key)
                .compact();

        candidateToken = "Bearer " + Jwts.builder()
                .subject("candidate@hyrrapp.internal")
                .claim("userId", 101L)
                .claim("email", "candidate@hyrrapp.internal")
                .claim("role", "CANDIDATE")
                .claim("companyId", 10L)
                .issuer("hyrrapp-identity-service")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(key)
                .compact();
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
    }

    // =========================================================================
    // 1. Core Feature Flag Lifecycle & Defaults
    // =========================================================================
    @Nested
    @DisplayName("1. Flag Lifecycle & Seeding")
    class FlagLifecycleTests {

        @Test
        @DisplayName("Canonical flags are seeded automatically on startup")
        void testCanonicalFlagsSeeded() {
            List<FeatureFlagDto> flags = featureFlagService.listFlags();
            assertThat(flags).isNotEmpty();

            FeatureFlagDto webhookFlag = featureFlagService.getFlag("notification.channel.webhook.enabled");
            assertThat(webhookFlag).isNotNull();
            assertThat(webhookFlag.getCategory()).isEqualTo(FeatureFlagCategory.OPERATIONAL_KILL_SWITCH);
            assertThat(webhookFlag.isDefaultEnabled()).isTrue();
            assertThat(webhookFlag.isEmergencyDisabled()).isFalse();

            FeatureFlagDto renderingV2 = featureFlagService.getFlag("notification.v2.rendering.enabled");
            assertThat(renderingV2).isNotNull();
            assertThat(renderingV2.getCategory()).isEqualTo(FeatureFlagCategory.RELEASE);
            assertThat(renderingV2.isDefaultEnabled()).isFalse();
        }

        @Test
        @DisplayName("Creating new feature flag persists entity and creates audit record")
        void testCreateFeatureFlagWithAudit() {
            String testKey = "notification.pilot.custom-smtp.enabled";
            if (flagRepository.existsByFlagKey(testKey)) {
                flagRepository.findByFlagKey(testKey).ifPresent(flagRepository::delete);
            }

            CreateFeatureFlagRequest req = CreateFeatureFlagRequest.builder()
                    .flagKey(testKey)
                    .name("Pilot Custom SMTP Relay")
                    .description("Allows dedicated SMTP relay for enterprise tenants")
                    .category(FeatureFlagCategory.TENANT_TARGETED)
                    .defaultEnabled(false)
                    .rolloutPercentage(0)
                    .reason("Enterprise pilot onboarding")
                    .build();

            FeatureFlagDto created = featureFlagService.createFlag(req, "ADMIN_OPERATOR");
            assertThat(created).isNotNull();
            assertThat(created.getFlagKey()).isEqualTo(testKey);
            assertThat(created.getVersion()).isEqualTo(1L);

            List<FeatureFlagAuditDto> audits = featureFlagService.getFlagAudits(testKey);
            assertThat(audits).isNotEmpty();
            assertThat(audits.getFirst().getAction()).isEqualTo("CREATE");
            assertThat(audits.getFirst().getActor()).isEqualTo("ADMIN_OPERATOR");
        }
    }

    // =========================================================================
    // 2. Deterministic Percentage Rollout & Cohort Hashing
    // =========================================================================
    @Nested
    @DisplayName("2. Deterministic Percentage Rollouts")
    class RolloutEvaluationTests {

        @Test
        @DisplayName("Cohort bucket calculation is strictly deterministic across repeated evaluations")
        void testCohortBucketDeterminism() {
            String flagKey = "notification.smart.batching.enabled";

            int bucket1 = NotificationFeatureFlagServiceImpl.computeCohortBucket(flagKey, tenant10);
            int bucket2 = NotificationFeatureFlagServiceImpl.computeCohortBucket(flagKey, tenant10);
            int bucket3 = NotificationFeatureFlagServiceImpl.computeCohortBucket(flagKey, tenant10);

            assertThat(bucket1).isEqualTo(bucket2);
            assertThat(bucket2).isEqualTo(bucket3);
            assertThat(bucket1).isBetween(0, 99);
        }

        @Test
        @DisplayName("Tenants falling inside rollout percentage are enabled, outside are disabled")
        void testRolloutPercentageThreshold() {
            String flagKey = "notification.smart.batching.enabled";

            // Find a tenant ID whose bucket is < 50
            Long includedTenant = null;
            Long excludedTenant = null;

            for (long t = 100; t < 500; t++) {
                int b = NotificationFeatureFlagServiceImpl.computeCohortBucket(flagKey, t);
                if (b < 50 && includedTenant == null) {
                    includedTenant = t;
                } else if (b >= 50 && excludedTenant == null) {
                    excludedTenant = t;
                }
                if (includedTenant != null && excludedTenant != null) break;
            }

            assertThat(includedTenant).isNotNull();
            assertThat(excludedTenant).isNotNull();

            // Set rollout to 50%
            featureFlagService.adjustRolloutPercentage(flagKey, 50, "SRE_LEAD", "Scaling experiment to 50%");

            FeatureFlagEvaluationResult evalIncluded = featureFlagService.evaluate(flagKey, includedTenant);
            assertThat(evalIncluded.isEnabled()).isTrue();
            assertThat(evalIncluded.getReason()).contains("PERCENTAGE_ROLLOUT_MATCH");

            FeatureFlagEvaluationResult evalExcluded = featureFlagService.evaluate(flagKey, excludedTenant);
            assertThat(evalExcluded.isEnabled()).isFalse();
            assertThat(evalExcluded.getReason()).contains("PERCENTAGE_ROLLOUT_EXCLUDED");
        }
    }

    // =========================================================================
    // 3. Tenant-Specific Overrides & Multi-Tenant Isolation
    // =========================================================================
    @Nested
    @DisplayName("3. Tenant Overrides & Isolation")
    class TenantOverrideTests {

        @Test
        @DisplayName("Tenant override explicitly enables feature for Tenant A without affecting Tenant B")
        void testTenantOverrideIsolation() {
            String flagKey = "notification.v2.rendering.enabled";

            // Global default is false
            assertThat(featureFlagService.isEnabled(flagKey, tenant10)).isFalse();
            assertThat(featureFlagService.isEnabled(flagKey, tenant20)).isFalse();

            // Enable override for Tenant 10
            featureFlagService.setTenantOverride(flagKey, tenant10, true, "PILOT_MANAGER", "Whitelisting tenant 10 for v2 email");

            // Tenant 10 is enabled; Tenant 20 remains disabled
            assertThat(featureFlagService.isEnabled(flagKey, tenant10)).isTrue();
            FeatureFlagEvaluationResult res10 = featureFlagService.evaluate(flagKey, tenant10);
            assertThat(res10.getReason()).isEqualTo("TENANT_OVERRIDE_ENABLED");

            assertThat(featureFlagService.isEnabled(flagKey, tenant20)).isFalse();
            FeatureFlagEvaluationResult res20 = featureFlagService.evaluate(flagKey, tenant20);
            assertThat(res20.getReason()).isEqualTo("GLOBAL_DEFAULT_DISABLED");

            // Clean up override
            featureFlagService.removeTenantOverride(flagKey, tenant10, "PILOT_MANAGER", "End of test");
            assertThat(featureFlagService.isEnabled(flagKey, tenant10)).isFalse();
        }
    }

    // =========================================================================
    // 4. Emergency Kill Switch & Precedence
    // =========================================================================
    @Nested
    @DisplayName("4. Emergency Kill Switch & Supreme Precedence")
    class EmergencyControlTests {

        @Test
        @DisplayName("Global emergency disable overrides active tenant overrides instantly")
        void testEmergencyDisableOverridesTenantOverride() {
            String flagKey = "notification.channel.webhook.enabled";

            // Establish tenant override as true
            featureFlagService.setTenantOverride(flagKey, tenant10, true, "ADMIN", "Tenant override active");
            assertThat(featureFlagService.isEnabled(flagKey, tenant10)).isTrue();

            // Trigger emergency disable
            featureFlagService.emergencyDisable(flagKey, "SECURITY_INCIDENT_RESPONDER", "Webhook receiver DDoS vulnerability reported");

            // Even though tenant override is true, emergency killswitch takes supreme precedence!
            FeatureFlagEvaluationResult eval = featureFlagService.evaluate(flagKey, tenant10);
            assertThat(eval.isEnabled()).isFalse();
            assertThat(eval.getReason()).isEqualTo("EMERGENCY_KILL_SWITCH_ACTIVE");

            // Restore from emergency
            featureFlagService.restoreFromEmergency(flagKey, "SECURITY_INCIDENT_RESPONDER", "Vulnerability patched");

            // Normal evaluation resumes (tenant override is honored again)
            assertThat(featureFlagService.isEnabled(flagKey, tenant10)).isTrue();

            // Cleanup
            featureFlagService.removeTenantOverride(flagKey, tenant10, "ADMIN", "Cleanup");
        }

        @Test
        @DisplayName("Notification channel selector suppresses webhook channel when emergency disabled")
        void testChannelSelectorSuppressesWhenEmergencyDisabled() {
            String flagKey = "notification.channel.webhook.enabled";

            NotificationDecisionRequest req = NotificationDecisionRequest.builder()
                    .tenantId(tenant10)
                    .userId(501L)
                    .type(NotificationType.GENERAL)
                    .requestedChannel(NotificationChannel.WEBHOOK)
                    .webhookUrl("https://webhook.tenant10.internal/events")
                    .build();

            // 1. Normal state: webhook enabled
            featureFlagService.restoreFromEmergency(flagKey, "ADMIN", "Ensure active");
            NotificationChannelSelector.ChannelSelectionResult normalResult = channelSelector.selectChannels(
                    req, com.hyrrapp.notification.catalog.NotificationFeatureId.ENTERPRISE_WEBHOOK, false, com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose.RECRUITMENT_TRANSACTIONAL
            );
            assertThat(normalResult.getSelectedChannels()).contains(NotificationChannel.WEBHOOK);

            // 2. Emergency disable webhook channel
            featureFlagService.emergencyDisable(flagKey, "SRE_LEAD", "Downstream webhook broker degradation");
            NotificationChannelSelector.ChannelSelectionResult emergencyResult = channelSelector.selectChannels(
                    req, com.hyrrapp.notification.catalog.NotificationFeatureId.ENTERPRISE_WEBHOOK, false, com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose.RECRUITMENT_TRANSACTIONAL
            );

            // Webhook is excluded and marked non-operational
            assertThat(emergencyResult.getSelectedChannels()).doesNotContain(NotificationChannel.WEBHOOK);
            assertThat(emergencyResult.getSuppressedChannels()).containsKey(NotificationChannel.WEBHOOK);
            assertThat(emergencyResult.getSuppressedChannels().get(NotificationChannel.WEBHOOK)).contains("Channel disabled by operational feature flag");

            // Restore
            featureFlagService.restoreFromEmergency(flagKey, "SRE_LEAD", "Outage mitigated");
        }
    }

    // =========================================================================
    // 5. Spring Security RBAC on Administrative Endpoints
    // =========================================================================
    @Nested
    @DisplayName("5. Administrative API Security & RBAC")
    class AdminSecurityTests {

        @Test
        @DisplayName("SuperAdmin can query, update, and manage feature flags via REST API")
        void testSuperAdminCanManageFlags() throws Exception {
            mockMvc.perform(get("/api/admin/feature-flags")
                            .header("Authorization", superAdminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success", is(true)))
                    .andExpect(jsonPath("$.data").isArray());

            // Emergency disable via API
            EmergencyControlRequest req = new EmergencyControlRequest("Administrative test kill switch");
            mockMvc.perform(post("/api/admin/feature-flags/notification.digest.workflow.enabled/emergency-disable")
                            .header("Authorization", superAdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success", is(true)));

            // Restore via API
            mockMvc.perform(post("/api/admin/feature-flags/notification.digest.workflow.enabled/restore")
                            .header("Authorization", superAdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success", is(true)));
        }

        @Test
        @DisplayName("Unprivileged candidate role is rejected with HTTP 403 Forbidden on admin APIs")
        void testCandidateRoleForbiddenOnAdminApis() throws Exception {
            mockMvc.perform(get("/api/admin/feature-flags")
                            .header("Authorization", candidateToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Anonymous caller is rejected with HTTP 401 Unauthorized on admin APIs")
        void testAnonymousCallerUnauthorizedOnAdminApis() throws Exception {
            mockMvc.perform(get("/api/admin/feature-flags"))
                    .andExpect(status().isUnauthorized());
        }
    }
}

