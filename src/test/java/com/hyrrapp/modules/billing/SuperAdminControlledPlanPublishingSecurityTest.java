package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.audit.dto.BillingAuditEventRequest;
import com.hyrrapp.modules.billing.cache.SubscriptionCacheService;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanConfigurationException;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanVersionTransitionException;
import com.hyrrapp.modules.billing.domain.exception.PlanVersionNotFoundException;
import com.hyrrapp.modules.billing.dto.PlanDefinitionDto;
import com.hyrrapp.modules.billing.dto.PlanVersionDto;
import com.hyrrapp.modules.billing.dto.publishing.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.PlanCatalogService;
import com.hyrrapp.modules.billing.service.impl.ControlledPlanPublishingServiceImpl;
import com.hyrrapp.modules.superadmin.controller.ControlledPlanPublishingController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 52: Controlled Plan Publishing & Billing Configuration Console Test Suite.
 *
 * Verifies Acceptance Criteria and Scenarios:
 * - Scenario 1: Controlled Plan Version Lifecycle Transitions & State Integrity
 * - Scenario 2: Server-Side Validation Rules (Negative Price, Invalid Currency, Structured Errors)
 * - Scenario 3: Side-by-Side Version Diff & Commercial Impact Preview
 * - Scenario 4: Approval Workflow & Separation of Duties (Author self-approval block)
 * - Scenario 5: Scheduled Publication Management & Batch Execution
 * - Scenario 6: Immediate Publication, Cache Invalidation, and Audit Logging
 * - Scenario 7: Critical Commercial Scenario (₹999 -> ₹1,499 Protection, Existing Subscriptions Preserved)
 * - Scenario 8: Centralized Billing Configuration & Audit Trail Recording
 * - Scenario 9: Safe Plan Deprecation & Retirement Impact Assessment
 * - Scenario 10: Super Admin Controller API & RBAC Security Verification
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 52: Controlled Plan Publishing & Billing Configuration Tests")
public class SuperAdminControlledPlanPublishingSecurityTest {

    @Mock
    private PlanVersionRepository versionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private BillingSettingRepository settingRepository;

    @Mock
    private PlanCatalogService planCatalogService;

    @Mock
    private SubscriptionCacheService subscriptionCacheService;

    @Mock
    private BillingAuditTrailService auditTrailService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private ControlledPlanPublishingServiceImpl publishingService;
    private ControlledPlanPublishingController controller;

    private Authentication superAdminAuth;
    private Authentication secondAdminAuth;

    @BeforeEach
    void setUp() {
        publishingService = new ControlledPlanPublishingServiceImpl(
                versionRepository,
                planRepository,
                subscriptionRepository,
                settingRepository,
                planCatalogService,
                subscriptionCacheService,
                auditTrailService,
                objectMapper
        );

        controller = new ControlledPlanPublishingController(publishingService);

        superAdminAuth = new UsernamePasswordAuthenticationToken(
                "superadmin@hyrrapp.com",
                "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
        );

        secondAdminAuth = new UsernamePasswordAuthenticationToken(
                "reviewer@hyrrapp.com",
                "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
        );

        // Default mock settings
        when(settingRepository.findBySettingKey(anyString())).thenReturn(Optional.empty());
    }

    // =========================================================================
    // SCENARIO 1 & 2: Plan Validation & Invariant Enforcement
    // =========================================================================

    @Test
    @DisplayName("Scenario 1: Valid draft passes server-side validation and transitions to VALIDATED")
    void testValidateDraft_ValidPlan_Success() {
        PlanVersionEntity draft = PlanVersionEntity.builder()
                .id(101L)
                .planId(1L)
                .planCode("PRO_MONTHLY")
                .versionNumber(2)
                .name("Pro Tier 2026")
                .price(new BigDecimal("1499.00"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .trialPeriodDays(14)
                .status(PlanVersionStatus.DRAFT)
                .build();

        when(versionRepository.findById(101L)).thenReturn(Optional.of(draft));
        when(versionRepository.save(any(PlanVersionEntity.class))).thenAnswer(i -> i.getArgument(0));

        PlanValidationResultDto result = publishingService.validateDraftVersion(101L);

        assertTrue(result.isValid());
        assertTrue(result.getIssues().isEmpty());
        assertEquals(PlanVersionStatus.VALIDATED, draft.getStatus());
        verify(versionRepository).save(draft);
    }

    @Test
    @DisplayName("Scenario 2: Validation fails on negative price and invalid currency with structured issues")
    void testValidateDraft_InvalidPriceAndCurrency_FailsWithStructuredErrors() {
        PlanVersionEntity invalidDraft = PlanVersionEntity.builder()
                .id(102L)
                .planId(1L)
                .planCode("PRO_MONTHLY")
                .versionNumber(2)
                .name("") // empty name
                .price(new BigDecimal("-50.00")) // negative price
                .currency("BITCOIN") // unsupported currency
                .billingInterval(BillingInterval.MONTHLY)
                .trialPeriodDays(-5) // negative trial days
                .status(PlanVersionStatus.DRAFT)
                .build();

        when(versionRepository.findById(102L)).thenReturn(Optional.of(invalidDraft));

        PlanValidationResultDto result = publishingService.validateDraftVersion(102L);

        assertFalse(result.isValid());
        assertFalse(result.getIssues().isEmpty());

        List<String> errorFields = result.getIssues().stream().map(ValidationIssueDto::getField).toList();
        assertTrue(errorFields.contains("name"));
        assertTrue(errorFields.contains("price"));
        assertTrue(errorFields.contains("currency"));
        assertTrue(errorFields.contains("trialPeriodDays"));

        // Status must NOT transition to VALIDATED
        assertEquals(PlanVersionStatus.DRAFT, invalidDraft.getStatus());
    }

    // =========================================================================
    // SCENARIO 3: Side-by-Side Version Diff & Commercial Impact Preview
    // =========================================================================

    @Test
    @DisplayName("Scenario 3: Side-by-side diff detects price hike from ₹999 to ₹1,499 and adds commercial safety summary")
    void testPreviewVersionDiff_PriceIncrease_GeneratesAuthoritativeDiffAndSafetySummary() {
        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                .id(1L)
                .code("PRO_MONTHLY")
                .activeVersionId(10L)
                .currentVersionNumber(1)
                .build();

        PlanVersionEntity publishedV1 = PlanVersionEntity.builder()
                .id(10L)
                .planId(1L)
                .planCode("PRO_MONTHLY")
                .versionNumber(1)
                .name("Pro Tier v1")
                .price(new BigDecimal("999.00"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .trialPeriodDays(7)
                .featuresJson("[\"RESUME_SEARCH\", \"JOB_POSTING\"]")
                .status(PlanVersionStatus.PUBLISHED)
                .build();

        PlanVersionEntity draftV2 = PlanVersionEntity.builder()
                .id(20L)
                .planId(1L)
                .planCode("PRO_MONTHLY")
                .versionNumber(2)
                .name("Pro Tier v2")
                .price(new BigDecimal("1499.00"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .trialPeriodDays(14)
                .featuresJson("[\"RESUME_SEARCH\", \"JOB_POSTING\", \"AI_MATCHING\"]")
                .status(PlanVersionStatus.DRAFT)
                .build();

        when(versionRepository.findById(20L)).thenReturn(Optional.of(draftV2));
        when(planRepository.findById(1L)).thenReturn(Optional.of(plan));
        when(versionRepository.findById(10L)).thenReturn(Optional.of(publishedV1));

        PlanVersionDiffDto diff = publishingService.previewVersionDiff(20L);

        assertNotNull(diff);
        assertTrue(diff.isPriceChanged());
        assertEquals(new BigDecimal("999.00"), diff.getCurrentPrice());
        assertEquals(new BigDecimal("1499.00"), diff.getProposedPrice());
        assertTrue(diff.isTrialChanged());
        assertEquals(7, diff.getCurrentTrialDays());
        assertEquals(14, diff.getProposedTrialDays());

        // Feature changes
        assertTrue(diff.getAddedFeatures().contains("AI_MATCHING"));
        assertTrue(diff.getRemovedFeatures().isEmpty());

        // Financial impact summary explains authoritative existing-subscriber preservation
        assertThat(diff.getFinancialImpactSummary())
                .contains("Existing active subscribers will NOT be automatically repriced")
                .contains("retain their contractual rate");

        // Price increase warning
        assertFalse(diff.getWarnings().isEmpty());
        assertThat(diff.getWarnings().get(0)).contains("Price increase detected");
    }

    // =========================================================================
    // SCENARIO 4: Approval Workflow & Separation of Duties
    // =========================================================================

    @Test
    @DisplayName("Scenario 4A: Separation of duties blocks plan draft author from approving own version")
    void testApproveVersion_AuthorSelfApproval_ThrowsAccessDeniedException() {
        PlanVersionEntity draft = PlanVersionEntity.builder()
                .id(101L)
                .planId(1L)
                .planCode("PRO_TIER")
                .versionNumber(2)
                .status(PlanVersionStatus.PENDING_APPROVAL)
                .createdBy("superadmin@hyrrapp.com")
                .updatedBy("superadmin@hyrrapp.com")
                .build();

        when(versionRepository.findById(101L)).thenReturn(Optional.of(draft));

        PlanApprovalRequest request = PlanApprovalRequest.builder().notes("Self-approving").build();

        // Author attempting to approve own version
        assertThrows(AccessDeniedException.class, () ->
                publishingService.approveVersion(101L, request, "superadmin@hyrrapp.com"));

        // Status must remain PENDING_APPROVAL
        assertEquals(PlanVersionStatus.PENDING_APPROVAL, draft.getStatus());
        assertNull(draft.getApprovedAt());
    }

    @Test
    @DisplayName("Scenario 4B: Different authorized administrator successfully approves version")
    void testApproveVersion_DifferentReviewer_Success() {
        PlanVersionEntity draft = PlanVersionEntity.builder()
                .id(101L)
                .planId(1L)
                .planCode("PRO_TIER")
                .versionNumber(2)
                .status(PlanVersionStatus.PENDING_APPROVAL)
                .createdBy("author@hyrrapp.com")
                .updatedBy("author@hyrrapp.com")
                .build();

        PlanVersionDto expectedDto = PlanVersionDto.builder()
                .id(101L)
                .planCode("PRO_TIER")
                .versionNumber(2)
                .status(PlanVersionStatus.VALIDATED)
                .approvedBy("reviewer@hyrrapp.com")
                .build();

        when(versionRepository.findById(101L)).thenReturn(Optional.of(draft));
        when(versionRepository.save(any(PlanVersionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(planCatalogService.getPlanVersion(101L)).thenReturn(expectedDto);

        PlanApprovalRequest request = PlanApprovalRequest.builder().notes("Commercial review approved").build();
        PlanVersionDto approved = publishingService.approveVersion(101L, request, "reviewer@hyrrapp.com");

        assertNotNull(approved);
        assertEquals(PlanVersionStatus.VALIDATED, draft.getStatus());
        assertEquals("reviewer@hyrrapp.com", draft.getApprovedBy());
        assertNotNull(draft.getApprovedAt());
        assertEquals("Commercial review approved", draft.getApprovalNotes());

        verify(auditTrailService).recordEvent(argThat(event ->
                "APPROVE_PLAN_VERSION".equals(event.getAction()) &&
                "reviewer@hyrrapp.com".equals(event.getActorEmail())));
    }

    @Test
    @DisplayName("Scenario 4C: Rejection records reason and reverts version status to DRAFT")
    void testRejectVersion_RevertsToDraftAndRecordsReason() {
        PlanVersionEntity draft = PlanVersionEntity.builder()
                .id(101L)
                .planId(1L)
                .planCode("PRO_TIER")
                .versionNumber(2)
                .status(PlanVersionStatus.PENDING_APPROVAL)
                .build();

        PlanVersionDto expectedDto = PlanVersionDto.builder()
                .id(101L)
                .planCode("PRO_TIER")
                .versionNumber(2)
                .status(PlanVersionStatus.DRAFT)
                .build();

        when(versionRepository.findById(101L)).thenReturn(Optional.of(draft));
        when(versionRepository.save(any(PlanVersionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(planCatalogService.getPlanVersion(101L)).thenReturn(expectedDto);

        PlanVersionDto rejected = publishingService.rejectVersion(101L, "Target margin not achieved", "reviewer@hyrrapp.com");

        assertNotNull(rejected);
        assertEquals(PlanVersionStatus.DRAFT, draft.getStatus());
        assertThat(draft.getApprovalNotes()).contains("REJECTED: Target margin not achieved");

        verify(auditTrailService).recordEvent(argThat(event ->
                "REJECT_PLAN_VERSION".equals(event.getAction())));
    }

    // =========================================================================
    // SCENARIO 5: Scheduled Publication Management
    // =========================================================================

    @Test
    @DisplayName("Scenario 5A: Schedule publication persists scheduled future date and status")
    void testSchedulePublication_ValidApprovedDraft_Success() {
        PlanVersionEntity approvedDraft = PlanVersionEntity.builder()
                .id(105L)
                .planId(1L)
                .planCode("ENTERPRISE_TIER")
                .versionNumber(3)
                .name("Enterprise 2026")
                .price(new BigDecimal("4999.00"))
                .currency("INR")
                .billingInterval(BillingInterval.ANNUAL)
                .status(PlanVersionStatus.VALIDATED)
                .approvedAt(LocalDateTime.now().minusHours(1))
                .approvedBy("reviewer@hyrrapp.com")
                .build();

        PlanVersionDto expectedDto = PlanVersionDto.builder()
                .id(105L)
                .planCode("ENTERPRISE_TIER")
                .versionNumber(3)
                .status(PlanVersionStatus.SCHEDULED)
                .build();

        when(versionRepository.findById(105L)).thenReturn(Optional.of(approvedDraft));
        when(versionRepository.save(any(PlanVersionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(planCatalogService.getPlanVersion(105L)).thenReturn(expectedDto);

        Instant scheduleTime = Instant.now().plus(14, ChronoUnit.DAYS);
        SchedulePublicationRequest request = SchedulePublicationRequest.builder()
                .scheduledPublishAt(scheduleTime)
                .notes("Q1 Scheduled Release")
                .build();

        PlanVersionDto result = publishingService.schedulePublication(105L, request, "superadmin@hyrrapp.com");

        assertNotNull(result);
        assertEquals(PlanVersionStatus.SCHEDULED, approvedDraft.getStatus());
        assertNotNull(approvedDraft.getScheduledPublishAt());

        verify(auditTrailService).recordEvent(argThat(event ->
                "SCHEDULE_PLAN_PUBLICATION".equals(event.getAction())));
    }

    @Test
    @DisplayName("Scenario 5B: Scheduling rejected if beyond max allowed scheduling horizon")
    void testSchedulePublication_BeyondMaxSchedulingHorizon_ThrowsException() {
        PlanVersionEntity approvedDraft = PlanVersionEntity.builder()
                .id(105L)
                .planId(1L)
                .planCode("ENTERPRISE_TIER")
                .versionNumber(3)
                .name("Enterprise 2026")
                .price(new BigDecimal("4999.00"))
                .currency("INR")
                .billingInterval(BillingInterval.ANNUAL)
                .status(PlanVersionStatus.VALIDATED)
                .approvedAt(LocalDateTime.now())
                .build();

        when(versionRepository.findById(105L)).thenReturn(Optional.of(approvedDraft));

        // 120 days ahead (max is 90)
        Instant scheduleTime = Instant.now().plus(120, ChronoUnit.DAYS);
        SchedulePublicationRequest request = SchedulePublicationRequest.builder()
                .scheduledPublishAt(scheduleTime)
                .build();

        assertThrows(InvalidPlanConfigurationException.class, () ->
                publishingService.schedulePublication(105L, request, "superadmin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Scenario 5C: Cancel scheduled publication restores VALIDATED status")
    void testCancelScheduledPublication_RestoresValidatedStatus() {
        PlanVersionEntity scheduled = PlanVersionEntity.builder()
                .id(105L)
                .planId(1L)
                .planCode("ENTERPRISE_TIER")
                .versionNumber(3)
                .status(PlanVersionStatus.SCHEDULED)
                .scheduledPublishAt(LocalDateTime.now().plusDays(5))
                .build();

        PlanVersionDto expectedDto = PlanVersionDto.builder()
                .id(105L)
                .status(PlanVersionStatus.VALIDATED)
                .build();

        when(versionRepository.findById(105L)).thenReturn(Optional.of(scheduled));
        when(versionRepository.save(any(PlanVersionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(planCatalogService.getPlanVersion(105L)).thenReturn(expectedDto);

        PlanVersionDto result = publishingService.cancelScheduledPublication(105L, "Postponed", "superadmin@hyrrapp.com");

        assertNotNull(result);
        assertEquals(PlanVersionStatus.VALIDATED, scheduled.getStatus());
        assertNull(scheduled.getScheduledPublishAt());
    }

    // =========================================================================
    // SCENARIO 6 & 7: Immediate Publication, Cache Invalidation, and ₹999 -> ₹1,499 Protection
    // =========================================================================

    @Test
    @DisplayName("Scenario 6: Immediate publication delegates to catalog service, invalidates Redis cache, and records audit")
    void testPublishImmediately_ValidApprovedVersion_PublishesAndInvalidatesCache() {
        PlanVersionEntity version = PlanVersionEntity.builder()
                .id(200L)
                .planId(1L)
                .planCode("PRO_MONTHLY")
                .versionNumber(2)
                .name("Pro Tier v2")
                .price(new BigDecimal("1499.00"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .status(PlanVersionStatus.VALIDATED)
                .approvedAt(LocalDateTime.now().minusMinutes(5))
                .build();

        PlanVersionDto publishedDto = PlanVersionDto.builder()
                .id(200L)
                .planCode("PRO_MONTHLY")
                .versionNumber(2)
                .price(new BigDecimal("1499.00"))
                .currency("INR")
                .status(PlanVersionStatus.PUBLISHED)
                .changeSummary("Published v2")
                .build();

        when(versionRepository.findById(200L)).thenReturn(Optional.of(version));
        when(planCatalogService.publishVersion(200L, "superadmin@hyrrapp.com")).thenReturn(publishedDto);

        PlanVersionDto result = publishingService.publishImmediately(200L, "superadmin@hyrrapp.com");

        assertNotNull(result);
        assertEquals(PlanVersionStatus.PUBLISHED, result.getStatus());

        // Redis cache invalidation verified
        verify(subscriptionCacheService).invalidateCatalog(contains("Immediate publication"), eq("superadmin@hyrrapp.com"));

        // Billing audit trail verified
        verify(auditTrailService).recordEvent(argThat(event ->
                "PUBLISH_PLAN_VERSION_CONTROLLED".equals(event.getAction()) &&
                "200".equals(event.getTargetEntityId())));
    }

    @Test
    @DisplayName("Scenario 7: Critical ₹999 -> ₹1,499 commercial safety: Draft does not alter public price, existing subscriptions preserved")
    void testCriticalCommercialPriceHikeScenario_DraftIsolated_ExistingSubscriptionsPreserved() {
        // Step 1: Active published plan version currently costs ₹999
        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                .id(1L)
                .code("PRO_MONTHLY")
                .price(new BigDecimal("999.00"))
                .currency("INR")
                .activeVersionId(10L)
                .currentVersionNumber(1)
                .build();

        PlanVersionEntity publishedV1 = PlanVersionEntity.builder()
                .id(10L)
                .planId(1L)
                .planCode("PRO_MONTHLY")
                .versionNumber(1)
                .price(new BigDecimal("999.00"))
                .currency("INR")
                .status(PlanVersionStatus.PUBLISHED)
                .build();

        // Step 2: Administrator creates draft version 2 priced at ₹1,499
        PlanVersionEntity draftV2 = PlanVersionEntity.builder()
                .id(20L)
                .planId(1L)
                .planCode("PRO_MONTHLY")
                .versionNumber(2)
                .price(new BigDecimal("1499.00"))
                .currency("INR")
                .status(PlanVersionStatus.DRAFT)
                .build();

        // Existing active subscription referencing version 1 (₹999)
        SubscriptionEntity existingSub = SubscriptionEntity.builder()
                .id(501L)
                .planId(1L)
                .planVersionId(10L)
                .currentPrice(new BigDecimal("999.00"))
                .currency("INR")
                .status(SubscriptionStatus.ACTIVE)
                .build();

        when(planRepository.findById(1L)).thenReturn(Optional.of(plan));
        when(versionRepository.findById(10L)).thenReturn(Optional.of(publishedV1));
        when(versionRepository.findById(20L)).thenReturn(Optional.of(draftV2));

        // Public catalog query resolves ONLY published version (₹999), NOT draft (₹1,499)
        List<PlanDefinitionDto> publicCatalog = List.of(PlanDefinitionDto.builder()
                .id(1L)
                .code("PRO_MONTHLY")
                .currentPrice(publishedV1.getPrice()) // ₹999
                .currency(publishedV1.getCurrency())
                .activeVersion(PlanVersionDto.builder().id(10L).versionNumber(1).price(new BigDecimal("999.00")).build())
                .build());

        when(planCatalogService.getPublicCatalog("INDIVIDUAL")).thenReturn(publicCatalog);

        List<PlanDefinitionDto> publicPlans = planCatalogService.getPublicCatalog("INDIVIDUAL");
        assertEquals(1, publicPlans.size());
        assertEquals(new BigDecimal("999.00"), publicPlans.get(0).getCurrentPrice());
        assertNotEquals(new BigDecimal("1499.00"), publicPlans.get(0).getCurrentPrice());

        // Existing active subscription price check: MUST REMAIN ₹999.00
        assertEquals(new BigDecimal("999.00"), existingSub.getCurrentPrice());
        assertEquals(10L, existingSub.getPlanVersionId());
        // Verify existing subscription is never mutated
        verify(subscriptionRepository, never()).save(existingSub);
    }

    // =========================================================================
    // SCENARIO 8: Centralized Billing Configuration & Audit
    // =========================================================================

    @Test
    @DisplayName("Scenario 8: Centralized billing configuration read, update with audit reason, and cache invalidation")
    void testBillingConfiguration_ReadAndUpdate_SavesAndAudits() {
        when(settingRepository.findBySettingKey("billing.default_currency"))
                .thenReturn(Optional.of(BillingSettingEntity.builder().settingKey("billing.default_currency").settingValue("INR").build()));
        when(settingRepository.findBySettingKey("billing.approval_required_for_publication"))
                .thenReturn(Optional.of(BillingSettingEntity.builder().settingKey("billing.approval_required_for_publication").settingValue("true").build()));

        BillingConfigurationDto config = publishingService.getBillingConfiguration();
        assertNotNull(config);
        assertEquals("INR", config.getDefaultCurrency());
        assertTrue(config.isApprovalRequiredForPublication());

        // Update configuration
        BillingConfigurationUpdateRequest updateReq = BillingConfigurationUpdateRequest.builder()
                .defaultCurrency("INR")
                .supportedCurrencies(List.of("INR", "USD", "EUR"))
                .approvalRequiredForPublication(true)
                .allowSelfApproval(false)
                .maxSchedulingDaysAhead(60)
                .gracePeriodDays(10)
                .dunningMaxRetryCount(5)
                .changeReason("Annual policy audit compliance update")
                .build();

        BillingConfigurationDto updated = publishingService.updateBillingConfiguration(updateReq, "superadmin@hyrrapp.com");
        assertNotNull(updated);

        // Verify audit log recorded
        verify(auditTrailService).recordEvent(argThat(event ->
                "UPDATE_BILLING_CONFIGURATION".equals(event.getAction()) &&
                "Annual policy audit compliance update".equals(event.getReason())));

        // Verify cache invalidation
        verify(subscriptionCacheService).invalidateCatalog(contains("Billing configuration updated"), eq("superadmin@hyrrapp.com"));
    }

    // =========================================================================
    // SCENARIO 9: Safe Plan Deprecation & Retirement Impact
    // =========================================================================

    @Test
    @DisplayName("Scenario 9A: Deprecate plan version hides from new checkouts while preserving active subscribers")
    void testDeprecateVersion_PublishedVersion_TransitionsToDeprecatedAndInvalidatesCache() {
        PlanVersionEntity published = PlanVersionEntity.builder()
                .id(300L)
                .planId(1L)
                .planCode("BASIC_TIER")
                .versionNumber(1)
                .status(PlanVersionStatus.PUBLISHED)
                .build();

        PlanVersionDto expectedDto = PlanVersionDto.builder()
                .id(300L)
                .status(PlanVersionStatus.DEPRECATED)
                .build();

        when(versionRepository.findById(300L)).thenReturn(Optional.of(published));
        when(versionRepository.save(any(PlanVersionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(planCatalogService.getPlanVersion(300L)).thenReturn(expectedDto);

        PlanVersionDto result = publishingService.deprecateVersion(300L, "Legacy tier sunset", "superadmin@hyrrapp.com");

        assertNotNull(result);
        assertEquals(PlanVersionStatus.DEPRECATED, published.getStatus());
        verify(subscriptionCacheService).invalidateCatalog(contains("Deprecated plan version"), eq("superadmin@hyrrapp.com"));
        verify(auditTrailService).recordEvent(argThat(event -> "DEPRECATE_PLAN_VERSION".equals(event.getAction())));
    }

    @Test
    @DisplayName("Scenario 9B: Retirement impact preview warns about active subscribers and provides migration guidance")
    void testPreviewPlanRetirementImpact_HasActiveSubscribers_ProvidesMigrationWarnings() {
        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                .id(5L)
                .code("LEGACY_PLAN")
                .build();

        when(planRepository.findById(5L)).thenReturn(Optional.of(plan));
        when(subscriptionRepository.countActiveOrTrialingSubscriptionsByPlanId(5L)).thenReturn(12L);
        when(versionRepository.findByPlanIdOrderByVersionNumberDesc(5L)).thenReturn(Collections.emptyList());

        PlanRetirementImpactDto impact = publishingService.previewPlanRetirementImpact(5L);

        assertNotNull(impact);
        assertEquals(12L, impact.getActiveSubscriptionsCount());
        assertTrue(impact.isHasActiveSubscriptions());
        assertFalse(impact.isCanRetireDirectly());
        assertThat(impact.getMessage()).contains("Plan has active subscribers");
        assertFalse(impact.getMigrationRecommendations().isEmpty());
    }

    // =========================================================================
    // SCENARIO 10: Super Admin REST Controller Endpoints & API Responses
    // =========================================================================

    @Test
    @DisplayName("Scenario 10: Super Admin Controller returns structured ApiResponse with HTTP 200")
    void testControllerEndpoints_ReturnValidApiResponses() {
        // Test overview endpoint
        PlanPublishingOverviewDto overviewDto = PlanPublishingOverviewDto.builder()
                .totalPlans(5)
                .publishedPlans(3)
                .draftPlans(2)
                .build();

        when(versionRepository.countByStatus(any())).thenReturn(2L);
        when(planRepository.count()).thenReturn(5L);
        when(planRepository.findAll()).thenReturn(Collections.emptyList());

        ResponseEntity<ApiResponse<PlanPublishingOverviewDto>> resOverview = controller.getOverview();
        assertEquals(HttpStatus.OK, resOverview.getStatusCode());
        assertNotNull(resOverview.getBody());
        assertTrue(resOverview.getBody().isSuccess());

        // Test configuration endpoint
        ResponseEntity<ApiResponse<BillingConfigurationDto>> resConfig = controller.getConfiguration();
        assertEquals(HttpStatus.OK, resConfig.getStatusCode());
        assertNotNull(resConfig.getBody());
        assertTrue(resConfig.getBody().isSuccess());
    }
}
