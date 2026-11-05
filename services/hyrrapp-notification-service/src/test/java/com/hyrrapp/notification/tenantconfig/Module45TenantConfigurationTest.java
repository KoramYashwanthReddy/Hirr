package com.hyrrapp.notification.tenantconfig;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.NotificationServiceApplication;
import com.hyrrapp.notification.decision.NotificationChannelSelector;
import com.hyrrapp.notification.decision.NotificationDecisionRequest;
import com.hyrrapp.notification.enforcement.CompanyEntitlementDto;
import com.hyrrapp.notification.enforcement.SubscriptionEntitlementClient;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.featureflag.NotificationFeatureFlagService;
import com.hyrrapp.notification.redis.NotificationCacheService;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.tenantconfig.dto.*;
import com.hyrrapp.notification.tenantconfig.entity.NotificationTenantConfigurationAuditEntity;
import com.hyrrapp.notification.tenantconfig.entity.NotificationTenantConfigurationEntity;
import com.hyrrapp.notification.tenantconfig.repository.NotificationTenantConfigurationAuditRepository;
import com.hyrrapp.notification.tenantconfig.repository.NotificationTenantConfigurationRepository;
import com.hyrrapp.notification.tenantconfig.service.TenantConfigurationService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 45: Tenant-Specific Notification Configuration, Policy Isolation & Safe Customization Test Suite.
 */
@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
public class Module45TenantConfigurationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private TenantConfigurationService tenantConfigurationService;

    @Autowired
    private NotificationTenantConfigurationRepository configRepository;

    @Autowired
    private NotificationTenantConfigurationAuditRepository auditRepository;

    @Autowired
    private NotificationPreferenceRepository preferenceRepository;

    @Autowired
    private NotificationChannelSelector channelSelector;

    @Autowired
    private NotificationCacheService cacheService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired(required = false)
    private NotificationFeatureFlagService featureFlagService;

    @Autowired(required = false)
    private SubscriptionEntitlementClient entitlementClient;

    private MockMvc mockMvc;

    private String superAdminToken;
    private String tenant10AdminToken;
    private String tenant20AdminToken;
    private String tenant10UserToken;

    private final Long tenant10 = 10L;
    private final Long tenant20 = 20L;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String testSecret = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";
        SecretKey key = Keys.hmacShaKeyFor(testSecret.getBytes(StandardCharsets.UTF_8));
        long now = System.currentTimeMillis();

        this.superAdminToken = "Bearer " + Jwts.builder()
                .subject("superadmin@hyrrapp.com")
                .claim("userId", 1L)
                .claim("email", "superadmin@hyrrapp.com")
                .claim("role", "SUPER_ADMIN")
                .claim("companyId", 1L)
                .issuedAt(new Date(now))
                .expiration(new Date(now + 3600000))
                .signWith(key)
                .compact();

        this.tenant10AdminToken = "Bearer " + Jwts.builder()
                .subject("admin@tenant10.com")
                .claim("userId", 100L)
                .claim("email", "admin@tenant10.com")
                .claim("role", "COMPANY_ADMIN")
                .claim("companyId", tenant10)
                .issuedAt(new Date(now))
                .expiration(new Date(now + 3600000))
                .signWith(key)
                .compact();

        this.tenant20AdminToken = "Bearer " + Jwts.builder()
                .subject("admin@tenant20.com")
                .claim("userId", 200L)
                .claim("email", "admin@tenant20.com")
                .claim("role", "COMPANY_ADMIN")
                .claim("companyId", tenant20)
                .issuedAt(new Date(now))
                .expiration(new Date(now + 3600000))
                .signWith(key)
                .compact();

        this.tenant10UserToken = "Bearer " + Jwts.builder()
                .subject("candidate@tenant10.com")
                .claim("userId", 101L)
                .claim("email", "candidate@tenant10.com")
                .claim("role", "USER")
                .claim("companyId", tenant10)
                .issuedAt(new Date(now))
                .expiration(new Date(now + 3600000))
                .signWith(key)
                .compact();

        // Clear test tenant configuration records
        configRepository.findByTenantId(tenant10).ifPresent(configRepository::delete);
        configRepository.findByTenantId(tenant20).ifPresent(configRepository::delete);
        cacheService.evictTenantConfiguration(tenant10);
        cacheService.evictTenantConfiguration(tenant20);
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
        configRepository.findByTenantId(tenant10).ifPresent(configRepository::delete);
        configRepository.findByTenantId(tenant20).ifPresent(configRepository::delete);
        cacheService.evictTenantConfiguration(tenant10);
        cacheService.evictTenantConfiguration(tenant20);
    }

    @Nested
    @DisplayName("1. Platform Defaults & Resolution Hierarchy")
    class PrecedenceAndDefaultsTests {

        @Test
        @DisplayName("Inherits platform defaults when no tenant configuration exists")
        void testResolvesPlatformDefaultsWhenNoOverrideExists() {
            EffectiveTenantConfigurationDto effective = tenantConfigurationService.resolveEffectiveConfiguration(tenant10);

            assertThat(effective).isNotNull();
            assertThat(effective.getDefaultLocale()).isEqualTo("en");
            assertThat(effective.getReminderLeadTimeMinutes()).isEqualTo(15);
            assertThat(effective.getSenderDisplayName()).isEqualTo("HirrApp");
            assertThat(effective.getPrimaryBrandColorHex()).isEqualTo("#1D4ED8");
            assertThat(effective.isEmailChannelEnabled()).isTrue();
            assertThat(effective.isInAppChannelEnabled()).isTrue();
            assertThat(effective.isSmsChannelEnabled()).isFalse();
            assertThat(effective.isQuietHoursEnabled()).isFalse();

            Map<String, EffectiveSettingValue> explanation = effective.getSettingsExplanation();
            assertThat(explanation.get("defaultLocale").getSource()).isEqualTo(EffectiveSettingSource.PLATFORM_DEFAULT);
            assertThat(explanation.get("defaultLocale").isOverridden()).isFalse();
        }

        @Test
        @DisplayName("Applies explicit tenant overrides over platform defaults")
        void testAppliesExplicitTenantOverrides() {
            UpdateTenantConfigurationRequest request = UpdateTenantConfigurationRequest.builder()
                    .defaultLocale("es")
                    .reminderLeadTimeMinutes(1440) // 24 hours
                    .senderDisplayName("Acme Talent Network")
                    .primaryBrandColorHex("#059669")
                    .quietHoursEnabled(true)
                    .quietHoursStart("23:00")
                    .quietHoursEnd("07:00")
                    .changeReason("Configure Spanish locale and 24h reminder lead time")
                    .build();

            TenantConfigurationDto saved = tenantConfigurationService.updateTenantConfiguration(
                    tenant10, request, "admin@tenant10.com", "Initial setup", "corr-001");

            assertThat(saved.getRevision()).isEqualTo(1L);
            assertThat(saved.getDefaultLocale()).isEqualTo("es");

            EffectiveTenantConfigurationDto effective = tenantConfigurationService.resolveEffectiveConfiguration(tenant10);
            assertThat(effective.getDefaultLocale()).isEqualTo("es");
            assertThat(effective.getReminderLeadTimeMinutes()).isEqualTo(1440);
            assertThat(effective.getSenderDisplayName()).isEqualTo("Acme Talent Network");
            assertThat(effective.getPrimaryBrandColorHex()).isEqualTo("#059669");
            assertThat(effective.isQuietHoursEnabled()).isTrue();

            Map<String, EffectiveSettingValue> explanation = effective.getSettingsExplanation();
            assertThat(explanation.get("defaultLocale").getSource()).isEqualTo(EffectiveSettingSource.TENANT_OVERRIDE);
            assertThat(explanation.get("defaultLocale").isOverridden()).isTrue();
        }

        @Test
        @DisplayName("Global emergency kill switch overrides tenant configuration")
        void testEmergencyKillSwitchOverridesTenant() {
            // Tenant enables email
            tenantConfigurationService.updateTenantConfiguration(
                    tenant10,
                    UpdateTenantConfigurationRequest.builder().emailChannelEnabled(true).build(),
                    "admin@tenant10.com", "enable email", "corr-002");

            // Disable globally via feature flag
            if (featureFlagService != null) {
                featureFlagService.emergencyDisable("notification.channel.email.enabled", "SUPER_ADMIN", "Outage");
                cacheService.evictTenantConfiguration(tenant10);

                EffectiveTenantConfigurationDto effective = tenantConfigurationService.resolveEffectiveConfiguration(tenant10);
                assertThat(effective.isEmailChannelEnabled()).isFalse();
                assertThat(effective.getSettingsExplanation().get("emailChannelEnabled").getSource())
                        .isEqualTo(EffectiveSettingSource.MANDATORY_EMERGENCY_KILL_SWITCH);

                // Restore
                featureFlagService.restoreFromEmergency("notification.channel.email.enabled", "SUPER_ADMIN", "Outage resolved");
                cacheService.evictTenantConfiguration(tenant10);
            }
        }
    }

    @Nested
    @DisplayName("2. Strict Tenant Isolation")
    class TenantIsolationTests {

        @Test
        @DisplayName("Tenant A cannot view Tenant B's configuration via self-service API")
        void testTenantCannotAccessOtherTenantConfig() throws Exception {
            // Configure Tenant 10
            tenantConfigurationService.updateTenantConfiguration(
                    tenant10,
                    UpdateTenantConfigurationRequest.builder().senderDisplayName("Tenant 10 Branded").build(),
                    "admin@tenant10.com", "Tenant 10 Setup", "corr-iso-1");

            // Configure Tenant 20
            tenantConfigurationService.updateTenantConfiguration(
                    tenant20,
                    UpdateTenantConfigurationRequest.builder().senderDisplayName("Tenant 20 Branded").build(),
                    "admin@tenant20.com", "Tenant 20 Setup", "corr-iso-2");

            // Tenant 10 querying self-service GET receives strictly Tenant 10
            mockMvc.perform(get("/api/tenant/notification-configuration")
                            .header("Authorization", tenant10AdminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.tenantId").value(10))
                    .andExpect(jsonPath("$.data.senderDisplayName").value("Tenant 10 Branded"));

            // Tenant 20 querying self-service GET receives strictly Tenant 20
            mockMvc.perform(get("/api/tenant/notification-configuration")
                            .header("Authorization", tenant20AdminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.tenantId").value(20))
                    .andExpect(jsonPath("$.data.senderDisplayName").value("Tenant 20 Branded"));
        }

        @Test
        @DisplayName("Non-admin role (USER) is denied access to tenant configuration")
        void testUserRoleDeniedAccess() throws Exception {
            mockMvc.perform(get("/api/tenant/notification-configuration")
                            .header("Authorization", tenant10UserToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Unauthenticated request is rejected with 401")
        void testUnauthenticatedRequestRejected() throws Exception {
            mockMvc.perform(get("/api/tenant/notification-configuration"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Tenant A cannot view Tenant B's audit trail")
        void testTenantAuditTrailIsIsolated() throws Exception {
            tenantConfigurationService.updateTenantConfiguration(
                    tenant10,
                    UpdateTenantConfigurationRequest.builder().defaultLocale("fr").build(),
                    "admin@tenant10.com", "French setup", "corr-aud-1");

            tenantConfigurationService.updateTenantConfiguration(
                    tenant20,
                    UpdateTenantConfigurationRequest.builder().defaultLocale("de").build(),
                    "admin@tenant20.com", "German setup", "corr-aud-2");

            mockMvc.perform(get("/api/tenant/notification-configuration/audits")
                            .header("Authorization", tenant10AdminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                    .andExpect(jsonPath("$.data[*].tenantId", everyItem(is(10))));
        }
    }

    @Nested
    @DisplayName("3. Validation & Customization Catalog Rules")
    class ValidationCatalogTests {

        @Test
        @DisplayName("Rejects unsupported locale with 400 Bad Request")
        void testRejectsUnsupportedLocale() throws Exception {
            UpdateTenantConfigurationRequest invalid = UpdateTenantConfigurationRequest.builder()
                    .defaultLocale("ja") // Japanese not in allowed set (en, es, fr, de)
                    .build();

            mockMvc.perform(put("/api/tenant/notification-configuration")
                            .header("Authorization", tenant10AdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalid)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Rejects invalid reminder lead time (< 5 mins or > 10080 mins)")
        void testRejectsInvalidReminderLeadTime() throws Exception {
            UpdateTenantConfigurationRequest tooLow = UpdateTenantConfigurationRequest.builder()
                    .reminderLeadTimeMinutes(2)
                    .build();

            mockMvc.perform(put("/api/tenant/notification-configuration")
                            .header("Authorization", tenant10AdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(tooLow)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Rejects header injection attempts in sender display name")
        void testRejectsHeaderInjectionInSenderName() throws Exception {
            UpdateTenantConfigurationRequest injection = UpdateTenantConfigurationRequest.builder()
                    .senderDisplayName("Acme Corp\r\nBcc: attacker@evil.com")
                    .build();

            mockMvc.perform(put("/api/tenant/notification-configuration")
                            .header("Authorization", tenant10AdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(injection)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Rejects unsafe logo URL schemes like javascript:")
        void testRejectsUnsafeLogoUrl() throws Exception {
            UpdateTenantConfigurationRequest unsafeUrl = UpdateTenantConfigurationRequest.builder()
                    .logoUrl("javascript:alert(document.cookie)")
                    .build();

            mockMvc.perform(put("/api/tenant/notification-configuration")
                            .header("Authorization", tenant10AdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(unsafeUrl)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Rejects invalid brand color hex code")
        void testRejectsInvalidBrandColorHex() throws Exception {
            UpdateTenantConfigurationRequest invalidHex = UpdateTenantConfigurationRequest.builder()
                    .primaryBrandColorHex("not-a-color")
                    .build();

            mockMvc.perform(put("/api/tenant/notification-configuration")
                            .header("Authorization", tenant10AdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalidHex)))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("4. Concurrency Control & Optimistic Locking")
    class ConcurrencyAndLockingTests {

        @Test
        @DisplayName("Throws 409 Conflict when expectedRevision does not match current revision")
        void testOptimisticLockingConflict() throws Exception {
            // First update -> revision = 1
            tenantConfigurationService.updateTenantConfiguration(
                    tenant10,
                    UpdateTenantConfigurationRequest.builder().defaultLocale("es").build(),
                    "admin@tenant10.com", "v1", "corr-c1");

            // Second update -> revision = 2
            tenantConfigurationService.updateTenantConfiguration(
                    tenant10,
                    UpdateTenantConfigurationRequest.builder().defaultLocale("fr").expectedRevision(1L).build(),
                    "admin@tenant10.com", "v2", "corr-c2");

            // Stale update claiming expectedRevision = 1
            UpdateTenantConfigurationRequest staleRequest = UpdateTenantConfigurationRequest.builder()
                    .defaultLocale("de")
                    .expectedRevision(1L) // Stale! Current is 2
                    .build();

            mockMvc.perform(put("/api/tenant/notification-configuration")
                            .header("Authorization", tenant10AdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(staleRequest)))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    @DisplayName("5. Integration with Notification Workflows")
    class NotificationWorkflowIntegrationTests {

        @Test
        @DisplayName("Tenant default channel policy applies when recipient has not configured preferences")
        void testTenantDefaultChannelAppliesWhenUserHasNoPreference() {
            // Tenant disables email channel by default
            tenantConfigurationService.updateTenantConfiguration(
                    tenant10,
                    UpdateTenantConfigurationRequest.builder().emailChannelEnabled(false).build(),
                    "admin@tenant10.com", "Disable email default", "corr-wf-1");

            Long candidateId = 99999L; // Has no preference record
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .tenantId(tenant10)
                    .userId(candidateId)
                    .type(NotificationType.APPLICATION_STATUS_CHANGED)
                    .userEmail("candidate@test.com")
                    .build();

            NotificationChannelSelector.ChannelSelectionResult result =
                    channelSelector.selectChannels(request, com.hyrrapp.notification.catalog.NotificationFeatureId.RECRUITMENT_APPLICATION_UPDATE, false, null);

            assertThat(result.getSelectedChannels()).doesNotContain(NotificationChannel.EMAIL);
            assertThat(result.getSuppressedChannels()).containsKey(NotificationChannel.EMAIL);
        }

        @Test
        @DisplayName("Explicit user preference overrides tenant default channel policy")
        void testUserPreferenceOverridesTenantDefault() {
            // Tenant disables email channel by default
            tenantConfigurationService.updateTenantConfiguration(
                    tenant10,
                    UpdateTenantConfigurationRequest.builder().emailChannelEnabled(false).build(),
                    "admin@tenant10.com", "Disable email default", "corr-wf-2");

            Long candidateId = 88888L;
            preferenceRepository.save(NotificationPreference.builder()
                    .userId(candidateId)
                    .userEmail("optin@test.com")
                    .enabled(true)
                    .emailNotificationsEnabled(true) // User explicitly enabled!
                    .build());

            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .tenantId(tenant10)
                    .userId(candidateId)
                    .type(NotificationType.APPLICATION_STATUS_CHANGED)
                    .userEmail("optin@test.com")
                    .build();

            NotificationChannelSelector.ChannelSelectionResult result =
                    channelSelector.selectChannels(request, com.hyrrapp.notification.catalog.NotificationFeatureId.RECRUITMENT_APPLICATION_UPDATE, false, null);

            assertThat(result.getSelectedChannels()).contains(NotificationChannel.EMAIL);
        }

        @Test
        @DisplayName("Mandatory security notification bypasses both tenant and user preference opt-outs")
        void testMandatorySecurityBypassesTenantAndUserOptOuts() {
            tenantConfigurationService.updateTenantConfiguration(
                    tenant10,
                    UpdateTenantConfigurationRequest.builder().emailChannelEnabled(false).build(),
                    "admin@tenant10.com", "Disable email", "corr-wf-3");

            Long candidateId = 77777L;
            preferenceRepository.save(NotificationPreference.builder()
                    .userId(candidateId)
                    .userEmail("user@test.com")
                    .enabled(false) // User disabled all
                    .build());

            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .tenantId(tenant10)
                    .userId(candidateId)
                    .type(NotificationType.AUTH_PASSWORD_RESET_REQUESTED)
                    .userEmail("user@test.com")
                    .build();

            NotificationChannelSelector.ChannelSelectionResult result =
                    channelSelector.selectChannels(request, com.hyrrapp.notification.catalog.NotificationFeatureId.AUTH_PASSWORD_RESET, true, null); // isMandatorySecurity = true

            assertThat(result.getSelectedChannels()).contains(NotificationChannel.EMAIL);
        }
    }

    @Nested
    @DisplayName("6. Reset & SuperAdmin Privileged Cross-Tenant Controls")
    class ResetAndSuperAdminTests {

        @Test
        @DisplayName("Granular reset of a single setting restores platform default")
        void testGranularReset() {
            tenantConfigurationService.updateTenantConfiguration(
                    tenant10,
                    UpdateTenantConfigurationRequest.builder()
                            .defaultLocale("fr")
                            .reminderLeadTimeMinutes(1440)
                            .build(),
                    "admin@tenant10.com", "Setup", "corr-r1");

            // Reset only reminderLeadTimeMinutes
            tenantConfigurationService.resetTenantConfiguration(
                    tenant10, "reminderLeadTimeMinutes", "admin@tenant10.com", "Reset reminder", "corr-r2");

            EffectiveTenantConfigurationDto effective = tenantConfigurationService.resolveEffectiveConfiguration(tenant10);
            assertThat(effective.getDefaultLocale()).isEqualTo("fr"); // Kept!
            assertThat(effective.getReminderLeadTimeMinutes()).isEqualTo(15); // Reset to platform default!
        }

        @Test
        @DisplayName("Full reset deletes overrides and restores all platform defaults")
        void testFullReset() {
            tenantConfigurationService.updateTenantConfiguration(
                    tenant10,
                    UpdateTenantConfigurationRequest.builder().defaultLocale("de").build(),
                    "admin@tenant10.com", "Setup", "corr-r3");

            tenantConfigurationService.resetTenantConfiguration(
                    tenant10, null, "admin@tenant10.com", "Full reset", "corr-r4");

            EffectiveTenantConfigurationDto effective = tenantConfigurationService.resolveEffectiveConfiguration(tenant10);
            assertThat(effective.getDefaultLocale()).isEqualTo("en");
        }

        @Test
        @DisplayName("SuperAdmin can inspect, update, and reset configuration for any tenant")
        void testSuperAdminCrossTenantManagement() throws Exception {
            // SuperAdmin updates Tenant 10
            UpdateTenantConfigurationRequest superAdminUpdate = UpdateTenantConfigurationRequest.builder()
                    .senderDisplayName("SuperAdmin Managed Brand")
                    .build();

            mockMvc.perform(put("/api/admin/tenant-notification-configurations/10")
                            .header("Authorization", superAdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(superAdminUpdate)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.senderDisplayName").value("SuperAdmin Managed Brand"));

            // SuperAdmin reads Tenant 10
            mockMvc.perform(get("/api/admin/tenant-notification-configurations/10")
                            .header("Authorization", superAdminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.senderDisplayName").value("SuperAdmin Managed Brand"));

            // Non-admin attempting cross-tenant endpoint receives 403
            mockMvc.perform(get("/api/admin/tenant-notification-configurations/10")
                            .header("Authorization", tenant20AdminToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Dry-run preview compares current vs proposed without persisting")
        void testPreviewConfiguration() throws Exception {
            UpdateTenantConfigurationRequest previewReq = UpdateTenantConfigurationRequest.builder()
                    .defaultLocale("fr")
                    .reminderLeadTimeMinutes(60)
                    .build();

            mockMvc.perform(post("/api/tenant/notification-configuration/preview")
                            .header("Authorization", tenant10AdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(previewReq)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.currentEffective.defaultLocale").value("en"))
                    .andExpect(jsonPath("$.data.proposedEffective.defaultLocale").value("fr"))
                    .andExpect(jsonPath("$.data.modifiedSettings", hasItem("defaultLocale")));

            // Confirm not persisted
            EffectiveTenantConfigurationDto current = tenantConfigurationService.resolveEffectiveConfiguration(tenant10);
            assertThat(current.getDefaultLocale()).isEqualTo("en");
        }
    }
}
