package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralConfigurationEntity;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralConfigurationRepository;
import com.hyrrapp.modules.referral.service.impl.ReferralConfigurationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 08: Referral Configuration Management & Feature Flag Framework Service Tests")
class ReferralConfigurationServiceTest {

    @Mock
    private ReferralConfigurationRepository configurationRepository;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralAuditService auditService;

    private ReferralConfigurationValidator configurationValidator;
    private ReferralConfigurationServiceImpl configurationService;

    private Authentication superAdminAuth;
    private Authentication companyAdminAuth;
    private Authentication recruiterAuth;

    @BeforeEach
    void setUp() {
        configurationValidator = new ReferralConfigurationValidator();
        configurationService = new ReferralConfigurationServiceImpl(
                configurationRepository,
                configurationValidator,
                authorizationService,
                auditService
        );

        UserPrincipal superAdminPrincipal = new UserPrincipal(
                1L, "admin@hyrrapp.com", "secret", "Super", "Admin",
                Role.SUPER_ADMIN, true,
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
        );
        superAdminAuth = new UsernamePasswordAuthenticationToken(
                superAdminPrincipal, null, superAdminPrincipal.getAuthorities()
        );

        UserPrincipal companyAdminPrincipal = new UserPrincipal(
                10L, "owner@acme.com", "secret", "Acme", "Owner",
                Role.RECRUITER, true,
                List.of(new SimpleGrantedAuthority("ROLE_RECRUITER"))
        );
        companyAdminAuth = new UsernamePasswordAuthenticationToken(
                companyAdminPrincipal, null, companyAdminPrincipal.getAuthorities()
        );

        UserPrincipal recruiterPrincipal = new UserPrincipal(
                20L, "recruiter@acme.com", "secret", "Rec", "Ruiter",
                Role.RECRUITER, true,
                List.of(new SimpleGrantedAuthority("ROLE_RECRUITER"))
        );
        recruiterAuth = new UsernamePasswordAuthenticationToken(
                recruiterPrincipal, null, recruiterPrincipal.getAuthorities()
        );
    }

    // =========================================================================
    // 1. CATALOGUE & VALIDATOR UNIT TESTS
    // =========================================================================

    @Test
    @DisplayName("Catalogue defines 17 settings across 5 categories with 3 feature flags and 3 immutable security settings")
    void shouldDefineCompleteCanonicalCatalogue() {
        List<ReferralConfigurationDefinitionDto> all =
                configurationService.getConfigurationDefinitions(null, null);
        assertEquals(17, all.size());

        List<ReferralConfigurationDefinitionDto> featureFlags =
                configurationService.getConfigurationDefinitions(ReferralConfigCategory.FEATURE_FLAGS, true);
        assertEquals(3, featureFlags.size());

        long immutableCount = all.stream().filter(d -> !d.isEditable()).count();
        assertEquals(3L, immutableCount);
    }

    @Test
    @DisplayName("Validator enforces value types, numeric bounds, enum membership, secret prohibition, and campaign duration invariants")
    void shouldValidateTypesRangesEnumsAndSecrets() {
        // Valid integer within [1..200]
        assertEquals("50", configurationValidator.validateAndNormalizeValue(
                ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY,
                "50"
        ));

        // Out of range integer -> throws ReferralValidationException
        assertThrows(ReferralValidationException.class, () ->
                configurationValidator.validateAndNormalizeValue(
                        ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY,
                        "500"
                )
        );

        // Invalid enum -> throws ReferralValidationException
        assertThrows(ReferralValidationException.class, () ->
                configurationValidator.validateAndNormalizeValue(
                        ReferralConfigKey.DEFAULT_ATTRIBUTION_MODEL,
                        "INVALID_MODEL"
                )
        );

        // Secret / JWT material rejected
        assertThrows(ReferralValidationException.class, () ->
                configurationValidator.validateAndNormalizeValue(
                        ReferralConfigKey.DEFAULT_ATTRIBUTION_MODEL,
                        "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.sig"
                )
        );

        // Cross-setting invariant: min_campaign_duration_days > max_campaign_duration_days
        assertThrows(ReferralValidationException.class, () ->
                configurationValidator.validateCrossSettingConstraints(60, 30)
        );
    }

    // =========================================================================
    // 2. PRECEDENCE & FEATURE FLAG EVALUATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Precedence resolution: Company override overrides Platform default when allowed; reset restores Platform default")
    void shouldResolvePrecedenceBetweenPlatformAndCompanyOverride() {
        when(authorizationService.hasCompanyPermission(companyAdminAuth, ReferralPermission.REFERRAL_POLICY_READ, 101L))
                .thenReturn(true);

        ReferralConfigurationEntity platformRow = ReferralConfigurationEntity.builder()
                .id(1L)
                .configKey(ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY.getKey())
                .configScope(ReferralConfigScope.PLATFORM)
                .category(ReferralConfigCategory.REFERRAL_LIMITS)
                .valueType(ReferralConfigValueType.INTEGER)
                .configValue("25")
                .version(1L)
                .build();

        ReferralConfigurationEntity companyRow = ReferralConfigurationEntity.builder()
                .id(2L)
                .configKey(ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY.getKey())
                .configScope(ReferralConfigScope.COMPANY)
                .companyId(101L)
                .category(ReferralConfigCategory.REFERRAL_LIMITS)
                .valueType(ReferralConfigValueType.INTEGER)
                .configValue("40")
                .version(2L)
                .build();

        when(configurationRepository.findByConfigKeyAndConfigScopeAndCompanyIdIsNull(
                ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY.getKey(), ReferralConfigScope.PLATFORM))
                .thenReturn(Optional.of(platformRow));
        when(configurationRepository.findByConfigKeyAndConfigScopeAndCompanyId(
                ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY.getKey(), ReferralConfigScope.COMPANY, 101L))
                .thenReturn(Optional.of(companyRow));

        ReferralEffectiveConfigurationDto effective = configurationService.getEffectiveConfiguration(
                companyAdminAuth,
                ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY.getKey(),
                101L
        );

        assertEquals("40", effective.getEffectiveValue());
        assertEquals("25", effective.getPlatformValue());
        assertEquals("40", effective.getCompanyOverrideValue());
        assertEquals("COMPANY", effective.getEffectiveScope());
        assertTrue(effective.isOverriddenAtCompany());
    }

    @Test
    @DisplayName("Global platform disable blocks company-level feature flag enablement")
    void shouldBlockCompanyFeatureOverrideWhenGloballyDisabled() {
        when(authorizationService.hasCompanyPermission(companyAdminAuth, ReferralPermission.REFERRAL_POLICY_READ, 101L))
                .thenReturn(true);

        ReferralConfigurationEntity platformDisabled = ReferralConfigurationEntity.builder()
                .configKey(ReferralConfigKey.FEATURE_COMPANY_CAMPAIGNS.getKey())
                .configScope(ReferralConfigScope.PLATFORM)
                .category(ReferralConfigCategory.FEATURE_FLAGS)
                .valueType(ReferralConfigValueType.BOOLEAN)
                .configValue("false")
                .version(3L)
                .build();

        ReferralConfigurationEntity companyEnabled = ReferralConfigurationEntity.builder()
                .configKey(ReferralConfigKey.FEATURE_COMPANY_CAMPAIGNS.getKey())
                .configScope(ReferralConfigScope.COMPANY)
                .companyId(101L)
                .category(ReferralConfigCategory.FEATURE_FLAGS)
                .valueType(ReferralConfigValueType.BOOLEAN)
                .configValue("true")
                .version(1L)
                .build();

        when(configurationRepository.findByConfigKeyAndConfigScopeAndCompanyIdIsNull(
                ReferralConfigKey.REFERRAL_SUBSYSTEM_ENABLED.getKey(), ReferralConfigScope.PLATFORM))
                .thenReturn(Optional.empty());
        when(configurationRepository.findByConfigKeyAndConfigScopeAndCompanyIdIsNull(
                ReferralConfigKey.FEATURE_COMPANY_CAMPAIGNS.getKey(), ReferralConfigScope.PLATFORM))
                .thenReturn(Optional.of(platformDisabled));
        when(configurationRepository.findByConfigKeyAndConfigScopeAndCompanyId(
                ReferralConfigKey.FEATURE_COMPANY_CAMPAIGNS.getKey(), ReferralConfigScope.COMPANY, 101L))
                .thenReturn(Optional.of(companyEnabled));

        ReferralFeatureFlagEvaluationDto evaluation = configurationService.evaluateFeatureFlag(
                companyAdminAuth,
                ReferralConfigKey.FEATURE_COMPANY_CAMPAIGNS.getKey(),
                101L
        );

        assertFalse(evaluation.isEnabled());
        assertEquals("PLATFORM_GLOBAL_DISABLED", evaluation.getEffectiveScope());
    }

    @Test
    @DisplayName("Mandatory security lock keeps bounty disbursement settlement disabled regardless of database rows")
    void shouldEnforceMandatorySecurityRestrictionOnDisbursementFlag() {
        ReferralFeatureFlagEvaluationDto evaluation = configurationService.evaluateFeatureFlag(
                superAdminAuth,
                ReferralConfigKey.FEATURE_BOUNTY_DISBURSEMENT_SETTLEMENT.getKey(),
                null
        );

        assertFalse(evaluation.isEnabled());
        assertTrue(evaluation.isLockedByMandatoryRestriction());
        assertEquals("MANDATORY_PLATFORM_RESTRICTION", evaluation.getEffectiveScope());
    }

    // =========================================================================
    // 3. SECURITY, TENANT ISOLATION & OPTIMISTIC CONCURRENCY TESTS
    // =========================================================================

    @Test
    @DisplayName("Unauthenticated access is rejected with 401 UnauthorizedException")
    void shouldRejectUnauthenticatedAccess() {
        assertThrows(UnauthorizedException.class, () ->
                configurationService.getEffectiveConfigurations(null, null, null)
        );
    }

    @Test
    @DisplayName("Company Admin cannot modify PLATFORM-scoped configuration and triggers AUDIT_ACCESS_DENIED")
    void shouldRejectCompanyAdminModifyingPlatformConfiguration() {
        doThrow(new ReferralAccessDeniedException("REF-RBAC-001", "FORBIDDEN", "Platform admin permission required"))
                .when(authorizationService)
                .requirePermission(companyAdminAuth, ReferralPermission.REFERRAL_ADMINISTRATION_MANAGE);

        ReferralConfigurationUpdateRequest request = ReferralConfigurationUpdateRequest.builder()
                .configKey(ReferralConfigKey.REFERRAL_SUBSYSTEM_ENABLED.getKey())
                .scope("PLATFORM")
                .companyId(null)
                .value("false")
                .changeReason("Attempt unauthorized platform disable")
                .build();

        assertThrows(ReferralAccessDeniedException.class, () ->
                configurationService.updateConfiguration(companyAdminAuth, request)
        );

        verify(auditService).recordSecurityOrRejectionEvent(
                eq(companyAdminAuth),
                eq(ReferralAuditEventType.AUDIT_ACCESS_DENIED),
                isNull(),
                isNull(),
                eq(ReferralAuditOutcome.DENIED),
                contains("Denied unauthorized attempt to update PLATFORM configuration"),
                anyString()
        );
    }

    @Test
    @DisplayName("Company A Admin cannot read or modify Company B configuration and triggers AUDIT_ACCESS_DENIED")
    void shouldPreventCrossTenantConfigurationAccess() {
        when(authorizationService.hasCompanyPermission(eq(companyAdminAuth), any(ReferralPermission.class), eq(202L)))
                .thenReturn(false);

        assertThrows(ReferralAccessDeniedException.class, () ->
                configurationService.getEffectiveConfigurations(companyAdminAuth, 202L, null)
        );

        verify(auditService).recordSecurityOrRejectionEvent(
                eq(companyAdminAuth),
                eq(ReferralAuditEventType.AUDIT_ACCESS_DENIED),
                isNull(),
                eq(202L),
                eq(ReferralAuditOutcome.DENIED),
                contains("Denied cross-tenant or unauthorized configuration read"),
                anyString()
        );
    }

    @Test
    @DisplayName("Immutable security setting cannot be modified even by SUPER_ADMIN")
    void shouldPreventSuperAdminModifyingImmutableSecuritySetting() {
        ReferralConfigurationUpdateRequest request = ReferralConfigurationUpdateRequest.builder()
                .configKey(ReferralConfigKey.ENFORCE_ANTI_SELF_REFERRAL.getKey())
                .scope("PLATFORM")
                .companyId(null)
                .value("false")
                .changeReason("Try disabling anti-self-referral")
                .build();

        ReferralAccessDeniedException ex = assertThrows(ReferralAccessDeniedException.class, () ->
                configurationService.updateConfiguration(superAdminAuth, request)
        );
        assertEquals("REF-CFG-IMMUTABLE", ex.getRuleId());
        assertEquals("REFERRAL_POLICY_VIOLATION", ex.getErrorCode());
    }

    @Test
    @DisplayName("Optimistic concurrency control rejects stale expectedVersion with 409 Conflict")
    void shouldRejectStaleExpectedVersionOnConcurrentUpdate() {
        ReferralConfigurationEntity existing = ReferralConfigurationEntity.builder()
                .id(55L)
                .configKey(ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY.getKey())
                .configScope(ReferralConfigScope.COMPANY)
                .companyId(101L)
                .category(ReferralConfigCategory.REFERRAL_LIMITS)
                .valueType(ReferralConfigValueType.INTEGER)
                .configValue("30")
                .version(5L)
                .build();

        when(configurationRepository.findByConfigKeyAndConfigScopeAndCompanyId(
                ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY.getKey(), ReferralConfigScope.COMPANY, 101L))
                .thenReturn(Optional.of(existing));

        ReferralConfigurationUpdateRequest staleRequest = ReferralConfigurationUpdateRequest.builder()
                .configKey(ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY.getKey())
                .scope("COMPANY")
                .companyId(101L)
                .value("45")
                .expectedVersion(2L)
                .changeReason("Update with stale version 2")
                .build();

        ReferralConflictException conflict = assertThrows(ReferralConflictException.class, () ->
                configurationService.updateConfiguration(companyAdminAuth, staleRequest)
        );
        assertEquals("REF-CFG-CONFLICT", conflict.getRuleId());
        assertEquals("INVALID_STATUS_TRANSITION", conflict.getErrorCode());
        verify(configurationRepository, never()).save(any());
    }

    // =========================================================================
    // 4. CACHE INVALIDATION, AUDIT RECORDING & REAL APPLICATION INTEGRATION
    // =========================================================================

    @Test
    @DisplayName("Updating configuration persists change, invalidates cache immediately, and records Module 07 audit event")
    void shouldUpdateInvalidateCacheAndRecordAuditEvent() {
        when(authorizationService.hasCompanyPermission(companyAdminAuth, ReferralPermission.REFERRAL_POLICY_READ, 101L))
                .thenReturn(true);

        when(configurationRepository.findByConfigKeyAndConfigScopeAndCompanyIdIsNull(anyString(), eq(ReferralConfigScope.PLATFORM)))
                .thenReturn(Optional.empty());
        when(configurationRepository.findByConfigKeyAndConfigScopeAndCompanyId(
                ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY.getKey(), ReferralConfigScope.COMPANY, 101L))
                .thenReturn(Optional.empty());

        when(configurationRepository.save(any(ReferralConfigurationEntity.class)))
                .thenAnswer(inv -> {
                    ReferralConfigurationEntity saved = inv.getArgument(0);
                    saved.setId(99L);
                    saved.setUpdatedAt(LocalDateTime.now());
                    when(configurationRepository.findByConfigKeyAndConfigScopeAndCompanyId(
                            ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY.getKey(), ReferralConfigScope.COMPANY, 101L))
                            .thenReturn(Optional.of(saved));
                    return saved;
                });

        // Prime cache with default value ("20")
        ReferralEffectiveConfigurationDto before = configurationService.getEffectiveConfiguration(
                companyAdminAuth,
                ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY.getKey(),
                101L
        );
        assertEquals("20", before.getEffectiveValue());

        // Perform update to "60"
        ReferralConfigurationUpdateRequest updateReq = ReferralConfigurationUpdateRequest.builder()
                .configKey(ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY.getKey())
                .scope("COMPANY")
                .companyId(101L)
                .value("60")
                .changeReason("Increase active campaign cap for Q4")
                .build();

        ReferralEffectiveConfigurationDto after = configurationService.updateConfiguration(companyAdminAuth, updateReq);
        assertEquals("60", after.getEffectiveValue());
        assertEquals("COMPANY", after.getEffectiveScope());

        verify(auditService).recordEvent(
                eq(companyAdminAuth),
                eq(ReferralAuditEventType.REFERRAL_POLICY_UPDATED),
                eq("REFERRAL_CONFIGURATION"),
                isNull(),
                isNull(),
                isNull(),
                eq(101L),
                eq(ReferralAuditOutcome.SUCCESS),
                contains("Updated COMPANY referral configuration"),
                anyMap(),
                anyMap(),
                eq("Increase active campaign cap for Q4"),
                isNull(),
                eq("CONFIG_MANAGER"),
                anyMap()
        );
    }

    @Test
    @DisplayName("Real application consumer: verifyReferralSubmissionAllowed blocks submission when referral.submission.enabled is false")
    void shouldBlockReferralSubmissionWhenDisabledByConfiguration() {
        ReferralConfigurationEntity disabledRow = ReferralConfigurationEntity.builder()
                .configKey(ReferralConfigKey.REFERRAL_SUBMISSION_ENABLED.getKey())
                .configScope(ReferralConfigScope.COMPANY)
                .companyId(101L)
                .category(ReferralConfigCategory.GENERAL_SETTINGS)
                .valueType(ReferralConfigValueType.BOOLEAN)
                .configValue("false")
                .version(1L)
                .build();

        when(configurationRepository.findByConfigKeyAndConfigScopeAndCompanyIdIsNull(anyString(), eq(ReferralConfigScope.PLATFORM)))
                .thenReturn(Optional.empty());
        when(configurationRepository.findByConfigKeyAndConfigScopeAndCompanyId(
                ReferralConfigKey.REFERRAL_SUBMISSION_ENABLED.getKey(), ReferralConfigScope.COMPANY, 101L))
                .thenReturn(Optional.of(disabledRow));

        ReferralDomainException ex = assertThrows(ReferralDomainException.class, () ->
                configurationService.verifyReferralSubmissionAllowed(recruiterAuth, 101L)
        );
        assertEquals("REF-CFG-003", ex.getRuleId());
        assertEquals("REFERRAL_POLICY_VIOLATION", ex.getErrorCode());

        verify(auditService).recordSecurityOrRejectionEvent(
                eq(recruiterAuth),
                eq(ReferralAuditEventType.REFERRAL_OPERATION_REJECTED),
                isNull(),
                eq(101L),
                eq(ReferralAuditOutcome.REJECTED),
                contains("Referral submission blocked"),
                anyString()
        );
    }
}
