package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanVersionTransitionException;
import com.hyrrapp.modules.billing.domain.exception.PlanVersionImmutableException;
import com.hyrrapp.modules.billing.domain.model.Money;
import com.hyrrapp.modules.billing.domain.model.PlanLimits;
import com.hyrrapp.modules.billing.domain.model.PlanVersionAggregate;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.service.PlanCatalogService;
import com.hyrrapp.modules.billing.service.impl.PlanCatalogServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 04: Subscription Plan Catalog & Versioning Engine Tests")
class PlanVersioningTest {

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private PlanVersionRepository versionRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    private PlanCatalogService catalogService;

    @BeforeEach
    void setUp() {
        catalogService = new PlanCatalogServiceImpl(planRepository, versionRepository, auditLogRepository);
    }

    // ==========================================
    // 1. DOMAIN AGGREGATE & INVARIANT TESTS
    // ==========================================

    @Test
    @DisplayName("Aggregate: Should construct valid draft plan version")
    void shouldConstructValidPlanVersionAggregate() {
        PlanVersionAggregate version = PlanVersionAggregate.builder()
                .id(1L)
                .planId(10L)
                .planCode("PRO_MONTHLY")
                .versionNumber(1)
                .name("Professional Monthly")
                .description("Pro tier features")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(Money.of(BigDecimal.valueOf(4999), "INR"))
                .trialPeriodDays(14)
                .status(PlanVersionStatus.DRAFT)
                .build();

        assertNotNull(version);
        assertEquals(1, version.getVersionNumber());
        assertEquals("PRO_MONTHLY", version.getPlanCode());
        assertEquals(PlanVersionStatus.DRAFT, version.getStatus());
        assertTrue(version.getStatus().isEditable());
        assertFalse(version.getStatus().isPurchasable());
    }

    @Test
    @DisplayName("Aggregate: Invariant should reject negative price or trial days")
    void shouldRejectInvalidPriceOrTrialDays() {
        assertThrows(InvalidDomainInvariantException.class, () ->
                PlanVersionAggregate.builder()
                        .planId(10L)
                        .planCode("PRO_MONTHLY")
                        .versionNumber(1)
                        .name("Pro Plan")
                        .audience(PlanAudience.COMPANY)
                        .billingInterval(BillingInterval.MONTHLY)
                        .price(Money.of(BigDecimal.valueOf(-100), "INR"))
                        .build());

        assertThrows(InvalidDomainInvariantException.class, () ->
                PlanVersionAggregate.builder()
                        .planId(10L)
                        .planCode("PRO_MONTHLY")
                        .versionNumber(1)
                        .name("Pro Plan")
                        .audience(PlanAudience.COMPANY)
                        .billingInterval(BillingInterval.MONTHLY)
                        .price(Money.of(BigDecimal.valueOf(100), "INR"))
                        .trialPeriodDays(-7)
                        .build());
    }

    @Test
    @DisplayName("Immutability: Cannot update commercial terms once PUBLISHED")
    void shouldEnforceCommercialImmutabilityOnPublishedVersion() {
        PlanVersionAggregate version = PlanVersionAggregate.builder()
                .id(1L)
                .planId(10L)
                .planCode("PRO_MONTHLY")
                .versionNumber(1)
                .name("Professional Monthly")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(Money.of(BigDecimal.valueOf(4999), "INR"))
                .status(PlanVersionStatus.DRAFT)
                .build();

        // While in DRAFT, commercial terms are editable
        version.updateCommercialTerms(Money.of(BigDecimal.valueOf(5499), "INR"), BillingInterval.ANNUAL, 21, PlanLimits.defaults(), "admin@hyrrapp.com");
        assertEquals(Money.of(BigDecimal.valueOf(5499), "INR"), version.getPrice());
        assertEquals(BillingInterval.ANNUAL, version.getBillingInterval());

        // Publish version
        version.publish("admin@hyrrapp.com", LocalDateTime.now());
        assertEquals(PlanVersionStatus.PUBLISHED, version.getStatus());
        assertFalse(version.getStatus().isEditable());
        assertTrue(version.getStatus().isPurchasable());

        // Now, mutating commercial terms MUST throw PlanVersionImmutableException
        assertThrows(PlanVersionImmutableException.class, () ->
                version.updateCommercialTerms(Money.of(BigDecimal.valueOf(6999), "INR"), null, null, null, "admin@hyrrapp.com"));

        assertThrows(PlanVersionImmutableException.class, () ->
                version.updatePresentation("Attempted Name Change", "New desc", "summary", "admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Lifecycle Transitions: Valid draft -> published -> retired -> archived flow")
    void shouldTransitionThroughValidLifecycleStates() {
        PlanVersionAggregate version = PlanVersionAggregate.builder()
                .id(1L)
                .planId(10L)
                .planCode("PRO_MONTHLY")
                .versionNumber(1)
                .name("Professional Monthly")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(Money.of(BigDecimal.valueOf(4999), "INR"))
                .status(PlanVersionStatus.DRAFT)
                .build();

        // DRAFT -> PUBLISHED
        version.publish("publisher@hyrrapp.com", LocalDateTime.now());
        assertEquals(PlanVersionStatus.PUBLISHED, version.getStatus());
        assertNotNull(version.getPublishedAt());
        assertEquals("publisher@hyrrapp.com", version.getPublishedBy());

        // PUBLISHED -> RETIRED
        version.retire("admin@hyrrapp.com");
        assertEquals(PlanVersionStatus.RETIRED, version.getStatus());
        assertNotNull(version.getEffectiveEndDate());
        assertFalse(version.getStatus().isPurchasable());

        // RETIRED -> ARCHIVED
        version.archive("admin@hyrrapp.com");
        assertEquals(PlanVersionStatus.ARCHIVED, version.getStatus());
        assertTrue(version.getStatus().isTerminal());
    }

    @Test
    @DisplayName("Lifecycle: Prohibited transitions must be rejected")
    void shouldRejectProhibitedTransitions() {
        PlanVersionAggregate publishedVersion = PlanVersionAggregate.builder()
                .id(1L)
                .planId(10L)
                .planCode("PRO_MONTHLY")
                .versionNumber(1)
                .name("Pro Monthly")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(Money.of(BigDecimal.valueOf(4999), "INR"))
                .status(PlanVersionStatus.PUBLISHED)
                .build();

        // Cannot publish already published version
        assertThrows(InvalidPlanVersionTransitionException.class, () ->
                publishedVersion.publish("admin@hyrrapp.com", LocalDateTime.now()));

        // Cannot archive active published version directly without retiring
        assertThrows(InvalidPlanVersionTransitionException.class, () ->
                publishedVersion.archive("admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Cloning: Clones published version into new DRAFT with incremented version")
    void shouldCloneVersionIntoNewDraft() {
        PlanVersionAggregate version1 = PlanVersionAggregate.builder()
                .id(1L)
                .planId(10L)
                .planCode("PRO_MONTHLY")
                .versionNumber(1)
                .name("Professional Monthly")
                .description("V1 features")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(Money.of(BigDecimal.valueOf(4999), "INR"))
                .trialPeriodDays(14)
                .status(PlanVersionStatus.PUBLISHED)
                .build();

        PlanVersionAggregate draftV2 = version1.cloneAsDraft(2, "Price revision for Q4", "admin@hyrrapp.com");

        assertNotNull(draftV2);
        assertEquals(2, draftV2.getVersionNumber());
        assertEquals("PRO_MONTHLY", draftV2.getPlanCode());
        assertEquals(PlanVersionStatus.DRAFT, draftV2.getStatus());
        assertEquals(Money.of(BigDecimal.valueOf(4999), "INR"), draftV2.getPrice());
        assertEquals("Price revision for Q4", draftV2.getChangeSummary());
        assertTrue(draftV2.getStatus().isEditable());
    }

    // ==========================================
    // 2. APPLICATION SERVICE TESTS
    // ==========================================

    @Test
    @DisplayName("Service: Create new plan with initial published version")
    void testCreatePlanWithInitialPublishedVersion() {
        CreatePlanDraftRequest request = CreatePlanDraftRequest.builder()
                .name("Starter Company Plan")
                .code("STARTER_COMPANY")
                .description("Entry plan for small teams")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("2499"))
                .currency("INR")
                .trialPeriodDays(7)
                .features(List.of("5 Active Jobs", "50 Applicants"))
                .featureLimits(Map.of("jobs", 5, "resumes", 50))
                .publishImmediately(true)
                .build();

        when(planRepository.findByCode("STARTER_COMPANY")).thenReturn(Optional.empty());
        when(planRepository.save(any(SubscriptionPlanEntity.class))).thenAnswer(i -> {
            SubscriptionPlanEntity p = i.getArgument(0);
            p.setId(101L);
            return p;
        });
        when(versionRepository.save(any(PlanVersionEntity.class))).thenAnswer(i -> {
            PlanVersionEntity v = i.getArgument(0);
            v.setId(201L);
            return v;
        });

        PlanDefinitionDto result = catalogService.createPlan(request, "superadmin@hyrrapp.com");

        assertNotNull(result);
        assertEquals("STARTER_COMPANY", result.getCode());
        assertEquals("Starter Company Plan", result.getName());
        assertEquals(1, result.getCurrentVersionNumber());
        assertNotNull(result.getActiveVersion());
        assertEquals(PlanVersionStatus.PUBLISHED, result.getActiveVersion().getStatus());
        assertEquals(new BigDecimal("2499"), result.getActiveVersion().getPrice());
        verify(auditLogRepository, atLeastOnce()).save(any(BillingAuditLogEntity.class));
    }

    @Test
    @DisplayName("Service: Publishing a new version retires the existing published version")
    void testPublishingNewVersionRetiresPrevious() {
        Long planId = 101L;
        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                .id(planId)
                .code("PRO_MONTHLY")
                .name("Pro Monthly")
                .activeVersionId(201L)
                .currentVersionNumber(1)
                .price(new BigDecimal("4999"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .status(PlanStatus.ACTIVE)
                .build();

        PlanVersionEntity version1 = PlanVersionEntity.builder()
                .id(201L)
                .planId(planId)
                .planCode("PRO_MONTHLY")
                .versionNumber(1)
                .name("Pro Monthly V1")
                .price(new BigDecimal("4999"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .audience(PlanAudience.COMPANY)
                .status(PlanVersionStatus.PUBLISHED)
                .build();

        PlanVersionEntity version2 = PlanVersionEntity.builder()
                .id(202L)
                .planId(planId)
                .planCode("PRO_MONTHLY")
                .versionNumber(2)
                .name("Pro Monthly V2 Revised")
                .price(new BigDecimal("5999"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .audience(PlanAudience.COMPANY)
                .status(PlanVersionStatus.DRAFT)
                .build();

        when(versionRepository.findById(202L)).thenReturn(Optional.of(version2));
        when(versionRepository.findByPlanIdOrderByVersionNumberDesc(planId)).thenReturn(List.of(version2, version1));
        when(versionRepository.save(any(PlanVersionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        when(planRepository.save(any(SubscriptionPlanEntity.class))).thenAnswer(i -> i.getArgument(0));

        PlanVersionDto published = catalogService.publishVersion(202L, "superadmin@hyrrapp.com");

        assertNotNull(published);
        assertEquals(PlanVersionStatus.PUBLISHED, published.getStatus());
        assertEquals(2, published.getVersionNumber());
        assertEquals(new BigDecimal("5999"), published.getPrice());

        // Verify version 1 was retired
        assertEquals(PlanVersionStatus.RETIRED, version1.getStatus());
        assertNotNull(version1.getEffectiveEndDate());

        // Verify parent plan updated its active version pointer and commercial mirror
        assertEquals(202L, plan.getActiveVersionId());
        assertEquals(2, plan.getCurrentVersionNumber());
        assertEquals(new BigDecimal("5999"), plan.getPrice());
    }

    @Test
    @DisplayName("Service: Update draft version succeeds, but rejects updates on published version")
    void testUpdateDraftVersionValidation() {
        PlanVersionEntity draftVersion = PlanVersionEntity.builder()
                .id(301L)
                .planId(101L)
                .planCode("ENTERPRISE_ANNUAL")
                .versionNumber(1)
                .name("Enterprise Annual")
                .price(new BigDecimal("49999"))
                .currency("INR")
                .status(PlanVersionStatus.DRAFT)
                .build();

        when(versionRepository.findById(301L)).thenReturn(Optional.of(draftVersion));
        when(versionRepository.save(any(PlanVersionEntity.class))).thenAnswer(i -> i.getArgument(0));

        UpdatePlanVersionRequest updateReq = UpdatePlanVersionRequest.builder()
                .name("Enterprise Plus Annual")
                .price(new BigDecimal("54999"))
                .changeSummary("Adjusted pricing for inflation")
                .build();

        PlanVersionDto updated = catalogService.updateDraftVersion(301L, updateReq, "admin@hyrrapp.com");
        assertEquals("Enterprise Plus Annual", updated.getName());
        assertEquals(new BigDecimal("54999"), updated.getPrice());

        // Switch to PUBLISHED
        draftVersion.setStatus(PlanVersionStatus.PUBLISHED);
        assertThrows(PlanVersionImmutableException.class, () ->
                catalogService.updateDraftVersion(301L, updateReq, "admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Service: Public catalog returns ONLY published versions of active plans")
    void testPublicCatalogExcludesDrafts() {
        SubscriptionPlanEntity activePlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .code("ACTIVE_PLAN")
                .name("Active Plan")
                .status(PlanStatus.ACTIVE)
                .audience(PlanAudience.COMPANY)
                .activeVersionId(11L)
                .build();

        SubscriptionPlanEntity inactivePlan = SubscriptionPlanEntity.builder()
                .id(2L)
                .code("INACTIVE_PLAN")
                .name("Inactive Plan")
                .status(PlanStatus.INACTIVE)
                .audience(PlanAudience.COMPANY)
                .build();

        PlanVersionEntity publishedVersion = PlanVersionEntity.builder()
                .id(11L)
                .planId(1L)
                .planCode("ACTIVE_PLAN")
                .versionNumber(1)
                .name("Active Plan V1")
                .price(new BigDecimal("1999"))
                .currency("INR")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .status(PlanVersionStatus.PUBLISHED)
                .build();

        when(planRepository.findByStatus(PlanStatus.ACTIVE)).thenReturn(List.of(activePlan));
        when(versionRepository.findById(11L)).thenReturn(Optional.of(publishedVersion));

        List<PlanDefinitionDto> publicCatalog = catalogService.getPublicCatalog("COMPANY");

        assertEquals(1, publicCatalog.size());
        assertEquals("ACTIVE_PLAN", publicCatalog.get(0).getCode());
        assertNotNull(publicCatalog.get(0).getActiveVersion());
        assertEquals(PlanVersionStatus.PUBLISHED, publicCatalog.get(0).getActiveVersion().getStatus());
    }
}
