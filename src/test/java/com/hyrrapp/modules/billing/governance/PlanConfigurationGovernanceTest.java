package com.hyrrapp.modules.billing.governance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.cache.SubscriptionCacheService;
import com.hyrrapp.modules.billing.capability.PlanCapabilityEntity;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.capability.PlanCapabilityStatus;
import com.hyrrapp.modules.billing.catalog.FeatureAudience;
import com.hyrrapp.modules.billing.catalog.FeatureCategory;
import com.hyrrapp.modules.billing.catalog.FeatureClassification;
import com.hyrrapp.modules.billing.catalog.FeatureStatus;
import com.hyrrapp.modules.billing.catalog.SubscriptionFeatureCatalogService;
import com.hyrrapp.modules.billing.catalog.dto.FeatureCatalogDto;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanConfigurationException;
import com.hyrrapp.modules.billing.dto.PlanVersionDto;
import com.hyrrapp.modules.billing.dto.publishing.*;
import com.hyrrapp.modules.billing.catalog.EntitlementType;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import com.hyrrapp.modules.billing.planbuilder.dto.PlanFeatureConfigurationItemDto;
import com.hyrrapp.modules.billing.planbuilder.dto.SavePlanConfigurationRequest;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.ControlledPlanPublishingService;
import com.hyrrapp.modules.billing.service.PlanCatalogService;
import com.hyrrapp.modules.billing.service.impl.PlanVersionGovernanceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 59 — Subscription Configuration Audit, Versioning, Approval & Safe Propagation")
public class PlanConfigurationGovernanceTest {

    @Mock private PlanVersionRepository versionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private PlanCapabilityRepository capabilityRepository;
    @Mock private SubscriptionFeatureCatalogService catalogService;
    @Mock private ControlledPlanPublishingService publishingService;
    @Mock private PlanCatalogService planCatalogService;
    @Mock private SubscriptionCacheService subscriptionCacheService;
    @Mock private BillingAuditTrailService auditTrailService;
    @Mock private DomainEventPublisher domainEventPublisher;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private PlanVersionGovernanceServiceImpl governanceService;

    private SubscriptionPlanEntity samplePlan;
    private PlanVersionEntity activeVersion1;
    private FeatureCatalogDto mandatoryAuthFeature;
    private FeatureCatalogDto quotaApplicationsFeature;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(governanceService, "domainEventPublisher", domainEventPublisher);

        samplePlan = SubscriptionPlanEntity.builder()
                .id(100L)
                .code("pro-candidate")
                .name("Pro Candidate Plan")
                .description("Professional job seeker tools")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .billingInterval(BillingInterval.MONTHLY)
                .price(BigDecimal.valueOf(499.00))
                .currency("INR")
                .trialPeriodDays(7)
                .activeVersionId(10L)
                .currentVersionNumber(1)
                .version(1L)
                .status(PlanStatus.ACTIVE)
                .featuresJson("[\"core.auth\",\"candidate.applications.submission\"]")
                .featureLimitsJson("{\"candidate.applications.submission\":{\"enabled\":true,\"limit\":50,\"isUnlimited\":false}}")
                .build();

        activeVersion1 = PlanVersionEntity.builder()
                .id(10L)
                .planId(100L)
                .planCode("pro-candidate")
                .versionNumber(1)
                .name("Pro Candidate Plan")
                .description("Initial release")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .billingInterval(BillingInterval.MONTHLY)
                .price(BigDecimal.valueOf(499.00))
                .currency("INR")
                .trialPeriodDays(7)
                .status(PlanVersionStatus.PUBLISHED)
                .featuresJson("[\"core.auth\",\"candidate.applications.submission\"]")
                .featureLimitsJson("{\"candidate.applications.submission\":{\"enabled\":true,\"limit\":50,\"isUnlimited\":false}}")
                .publishedAt(LocalDateTime.now().minusDays(30))
                .publishedBy("founder@hyrrapp.com")
                .createdBy("founder@hyrrapp.com")
                .version(0L)
                .build();

        mandatoryAuthFeature = FeatureCatalogDto.builder()
                .featureKey("core.auth")
                .displayName("Core Identity & Authentication")
                .category(FeatureCategory.CORE_PLATFORM)
                .entitlementType(EntitlementType.BOOLEAN)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .audience(FeatureAudience.INDIVIDUAL_USER)
                .isMandatory(true)
                .status(FeatureStatus.ACTIVE)
                .build();

        quotaApplicationsFeature = FeatureCatalogDto.builder()
                .featureKey("candidate.applications.submission")
                .displayName("Monthly Application Submissions")
                .category(FeatureCategory.CANDIDATE_SERVICES)
                .entitlementType(EntitlementType.NUMERIC_LIMIT)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .audience(FeatureAudience.INDIVIDUAL_USER)
                .isMandatory(false)
                .status(FeatureStatus.ACTIVE)
                .build();

        when(planRepository.findById(100L)).thenReturn(Optional.of(samplePlan));
        when(versionRepository.findById(10L)).thenReturn(Optional.of(activeVersion1));

        when(catalogService.listFeatures(any(), eq(FeatureAudience.INDIVIDUAL_USER), any(), eq(FeatureStatus.ACTIVE), any()))
                .thenReturn(List.of(mandatoryAuthFeature, quotaApplicationsFeature));

        when(planCatalogService.getPlanVersion(anyLong())).thenAnswer(inv -> {
            Long vId = inv.getArgument(0);
            return PlanVersionDto.builder()
                    .id(vId)
                    .planId(100L)
                    .planCode("pro-candidate")
                    .versionNumber(2)
                    .name("Pro Candidate Plan")
                    .status(PlanVersionStatus.VALIDATED)
                    .price(BigDecimal.valueOf(499.00))
                    .build();
        });

        when(publishingService.getBillingConfiguration()).thenReturn(BillingConfigurationDto.builder()
                .approvalRequiredForPublication(true)
                .allowSelfApproval(false)
                .build());

        when(publishingService.validateDraftVersion(anyLong())).thenReturn(PlanValidationResultDto.builder()
                .valid(true)
                .issues(Collections.emptyList())
                .build());
    }

    @Nested
    @DisplayName("1. Draft Configuration Creation & Validation")
    class DraftCreationTests {

        @Test
        @DisplayName("Creates validated draft version with version-scoped capabilities")
        void testCreateDraftVersionSuccess() {
            when(versionRepository.findByPlanIdAndStatus(100L, PlanVersionStatus.DRAFT)).thenReturn(new ArrayList<>());
            when(versionRepository.findByPlanIdAndStatus(100L, PlanVersionStatus.VALIDATED)).thenReturn(new ArrayList<>());
            when(versionRepository.findFirstByPlanIdOrderByVersionNumberDesc(100L)).thenReturn(Optional.of(activeVersion1));

            when(versionRepository.save(any(PlanVersionEntity.class))).thenAnswer(inv -> {
                PlanVersionEntity entity = inv.getArgument(0);
                if (entity.getId() == null) entity.setId(20L);
                return entity;
            });

            PlanFeatureConfigurationItemDto authItem = PlanFeatureConfigurationItemDto.builder()
                    .featureKey("core.auth")
                    .displayName("Core Identity")
                    .enabled(true)
                    .entitlementType(EntitlementType.BOOLEAN)
                    .build();

            PlanFeatureConfigurationItemDto appItem = PlanFeatureConfigurationItemDto.builder()
                    .featureKey("candidate.applications.submission")
                    .displayName("Applications")
                    .enabled(true)
                    .entitlementType(EntitlementType.NUMERIC_LIMIT)
                    .numericLimit(75L)
                    .isUnlimited(false)
                    .build();

            SavePlanConfigurationRequest request = SavePlanConfigurationRequest.builder()
                    .planId(100L)
                    .version(1L)
                    .features(List.of(authItem, appItem))
                    .build();

            PlanVersionDto result = governanceService.createOrUpdateDraftVersion(100L, request, "Increased monthly applications to 75", "admin@hyrrapp.com");

            assertThat(result).isNotNull();
            verify(versionRepository, atLeastOnce()).save(any(PlanVersionEntity.class));
            verify(capabilityRepository, atLeast(2)).save(any(PlanCapabilityEntity.class));
        }

        @Test
        @DisplayName("Rejects draft that attempts to disable mandatory platform capability")
        void testCannotDisableMandatoryFeatureInDraft() {
            PlanFeatureConfigurationItemDto authItem = PlanFeatureConfigurationItemDto.builder()
                    .featureKey("core.auth")
                    .displayName("Core Identity")
                    .enabled(false) // Mandatory disabled!
                    .entitlementType(EntitlementType.BOOLEAN)
                    .build();

            SavePlanConfigurationRequest request = SavePlanConfigurationRequest.builder()
                    .planId(100L)
                    .version(1L)
                    .features(List.of(authItem))
                    .build();

            assertThatThrownBy(() -> governanceService.createOrUpdateDraftVersion(100L, request, "Disable auth", "admin@hyrrapp.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot disable mandatory platform capability");
        }
    }

    @Nested
    @DisplayName("2. Diff & Impact Analysis")
    class DiffAndImpactTests {

        @Test
        @DisplayName("Accurately identifies quota reduction as sensitive downgrade affecting subscribers")
        void testDiffIdentifiesSensitiveDowngradeAndImpact() {
            PlanVersionDiffDto mockDiff = PlanVersionDiffDto.builder()
                    .planId(100L)
                    .planCode("pro-candidate")
                    .draftVersionId(20L)
                    .publishedVersionId(10L)
                    .hasPublishedVersion(true)
                    .modifiedLimits(Map.of("candidate.applications.submission", "Previous: 50 -> Proposed: 25"))
                    .affectedSubscribersCount(45)
                    .hasSensitiveDowngrades(true)
                    .approvalRequired(true)
                    .warnings(List.of("Quota reduction detected for [candidate.applications.submission]: 50 -> 25"))
                    .build();

            when(publishingService.previewVersionDiff(20L)).thenReturn(mockDiff);

            PlanVersionEntity draftEntity = PlanVersionEntity.builder()
                    .id(20L)
                    .planId(100L)
                    .planCode("pro-candidate")
                    .versionNumber(2)
                    .status(PlanVersionStatus.DRAFT)
                    .build();
            when(versionRepository.findById(20L)).thenReturn(Optional.of(draftEntity));

            PlanVersionDiffDto diff = governanceService.previewVersionDiffAndImpact(100L, 20L);

            assertThat(diff).isNotNull();
            assertThat(diff.isHasSensitiveDowngrades()).isTrue();
            assertThat(diff.isApprovalRequired()).isTrue();
            assertThat(diff.getAffectedSubscribersCount()).isEqualTo(45);
            assertThat(diff.getWarnings()).anyMatch(w -> w.contains("Quota reduction"));
        }
    }

    @Nested
    @DisplayName("3. Approval Workflow & Separation of Duties")
    class ApprovalWorkflowTests {

        @Test
        @DisplayName("Enforces Separation of Duties: Draft author cannot approve their own submission")
        void testSeparationOfDutiesSelfApprovalForbidden() {
            PlanVersionEntity pendingDraft = PlanVersionEntity.builder()
                    .id(20L)
                    .planId(100L)
                    .versionNumber(2)
                    .status(PlanVersionStatus.PENDING_APPROVAL)
                    .createdBy("charlie@hyrrapp.com")
                    .updatedBy("charlie@hyrrapp.com")
                    .build();

            when(versionRepository.findById(20L)).thenReturn(Optional.of(pendingDraft));

            // Charlie tries to approve Charlie's draft -> AccessDeniedException
            doThrow(new AccessDeniedException("Separation of duties enforced: Authors cannot approve their own plan draft version."))
                    .when(publishingService).approveVersion(eq(20L), any(), eq("charlie@hyrrapp.com"));

            assertThatThrownBy(() -> governanceService.approveVersion(100L, 20L, new PlanApprovalRequest("Looks good to me"), "charlie@hyrrapp.com"))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Separation of duties enforced");
        }

        @Test
        @DisplayName("Distinct supervisor/reviewer successfully approves pending draft")
        void testApprovalByDistinctReviewerSucceeds() {
            PlanVersionEntity pendingDraft = PlanVersionEntity.builder()
                    .id(20L)
                    .planId(100L)
                    .versionNumber(2)
                    .status(PlanVersionStatus.PENDING_APPROVAL)
                    .createdBy("charlie@hyrrapp.com")
                    .build();

            when(versionRepository.findById(20L)).thenReturn(Optional.of(pendingDraft));

            PlanVersionDto approvedDto = PlanVersionDto.builder()
                    .id(20L)
                    .planId(100L)
                    .versionNumber(2)
                    .status(PlanVersionStatus.VALIDATED)
                    .approvedBy("supervisor@hyrrapp.com")
                    .approvedAt(LocalDateTime.now())
                    .build();

            when(publishingService.approveVersion(eq(20L), any(), eq("supervisor@hyrrapp.com"))).thenReturn(approvedDto);

            PlanVersionDto result = governanceService.approveVersion(100L, 20L, new PlanApprovalRequest("Approved after review"), "supervisor@hyrrapp.com");

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo(PlanVersionStatus.VALIDATED);
            assertThat(result.getApprovedBy()).isEqualTo("supervisor@hyrrapp.com");
        }

        @Test
        @DisplayName("Rejection reverts pending approval version back to DRAFT")
        void testRejectionRevertsToDraft() {
            PlanVersionEntity pendingDraft = PlanVersionEntity.builder()
                    .id(20L)
                    .planId(100L)
                    .versionNumber(2)
                    .status(PlanVersionStatus.PENDING_APPROVAL)
                    .build();

            when(versionRepository.findById(20L)).thenReturn(Optional.of(pendingDraft));

            PlanVersionDto rejectedDto = PlanVersionDto.builder()
                    .id(20L)
                    .planId(100L)
                    .versionNumber(2)
                    .status(PlanVersionStatus.DRAFT)
                    .approvalNotes("REJECTED: Pricing adjustment required")
                    .build();

            when(publishingService.rejectVersion(eq(20L), anyString(), eq("reviewer@hyrrapp.com"))).thenReturn(rejectedDto);

            PlanVersionDto result = governanceService.rejectVersion(100L, 20L, "Pricing adjustment required", "reviewer@hyrrapp.com");

            assertThat(result.getStatus()).isEqualTo(PlanVersionStatus.DRAFT);
            assertThat(result.getApprovalNotes()).contains("REJECTED");
        }
    }

    @Nested
    @DisplayName("4. Atomic Activation, Concurrency & Propagation")
    class ActivationAndPropagationTests {

        @Test
        @DisplayName("Atomically activates approved version, supersedes previous active, syncs baseline capabilities & invalidates cache")
        void testAtomicActivationWorkflow() {
            PlanVersionEntity approvedVersion = PlanVersionEntity.builder()
                    .id(20L)
                    .planId(100L)
                    .planCode("pro-candidate")
                    .versionNumber(2)
                    .name("Pro Candidate Plan v2")
                    .status(PlanVersionStatus.VALIDATED)
                    .price(BigDecimal.valueOf(599.00))
                    .currency("INR")
                    .billingInterval(BillingInterval.MONTHLY)
                    .trialPeriodDays(14)
                    .approvedAt(LocalDateTime.now())
                    .approvedBy("lead@hyrrapp.com")
                    .featuresJson("[\"core.auth\",\"candidate.applications.submission\"]")
                    .featureLimitsJson("{\"candidate.applications.submission\":{\"enabled\":true,\"limit\":100,\"isUnlimited\":false}}")
                    .build();

            when(versionRepository.findById(20L)).thenReturn(Optional.of(approvedVersion));
            when(versionRepository.findByPlanIdOrderByVersionNumberDesc(100L)).thenReturn(List.of(approvedVersion, activeVersion1));
            when(versionRepository.save(any(PlanVersionEntity.class))).thenAnswer(inv -> inv.getArgument(0));
            when(planRepository.save(any(SubscriptionPlanEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            // Plan version capabilities for version 20
            PlanCapabilityEntity capAuth = PlanCapabilityEntity.builder()
                    .id(201L).planId(100L).planVersionId(20L).featureCode("core.auth").isIncluded(true).build();
            PlanCapabilityEntity capApps = PlanCapabilityEntity.builder()
                    .id(202L).planId(100L).planVersionId(20L).featureCode("candidate.applications.submission")
                    .isIncluded(true).numericLimit(100L).build();

            when(capabilityRepository.findByPlanVersionId(20L)).thenReturn(List.of(capAuth, capApps));
            when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(eq(100L), anyString()))
                    .thenReturn(Optional.empty());

            // Execute atomic activation
            governanceService.activateApprovedVersion(100L, 20L, 1L, "release-manager@hyrrapp.com");

            // 1. Verify previous version superseded
            assertThat(activeVersion1.getStatus()).isEqualTo(PlanVersionStatus.SUPERSEDED);
            assertThat(activeVersion1.getEffectiveEndDate()).isNotNull();

            // 2. Verify new version published
            assertThat(approvedVersion.getStatus()).isEqualTo(PlanVersionStatus.PUBLISHED);
            assertThat(approvedVersion.getPublishedAt()).isNotNull();
            assertThat(approvedVersion.getPublishedBy()).isEqualTo("release-manager@hyrrapp.com");

            // 3. Verify parent plan updated
            ArgumentCaptor<SubscriptionPlanEntity> planCaptor = ArgumentCaptor.forClass(SubscriptionPlanEntity.class);
            verify(planRepository).save(planCaptor.capture());
            SubscriptionPlanEntity savedPlan = planCaptor.getValue();
            assertThat(savedPlan.getActiveVersionId()).isEqualTo(20L);
            assertThat(savedPlan.getCurrentVersionNumber()).isEqualTo(2);
            assertThat(savedPlan.getPrice()).isEqualByComparingTo("599.00");

            // 4. Verify baseline capabilities synchronized for immediate Module 58 evaluation
            verify(capabilityRepository, atLeast(2)).save(any(PlanCapabilityEntity.class));

            // 5. Verify cache invalidation triggered
            verify(subscriptionCacheService).invalidateCatalog(contains("Activated version 2"), eq("release-manager@hyrrapp.com"));

            // 6. Verify domain outbox event published
            ArgumentCaptor<DomainEvent> eventCaptor = ArgumentCaptor.forClass(DomainEvent.class);
            verify(domainEventPublisher).publish(eventCaptor.capture());
            DomainEvent publishedEvent = eventCaptor.getValue();
            assertThat(publishedEvent.getEventType()).isEqualTo(EventType.SUBSCRIPTION_PLAN_CHANGED);
            assertThat(publishedEvent.getPayload().get("action")).isEqualTo("VERSION_ACTIVATED");
            assertThat(publishedEvent.getPayload().get("versionNumber")).isEqualTo(2);
        }

        @Test
        @DisplayName("Rejects activation when optimistic plan version conflict is detected")
        void testOptimisticLockingConflict() {
            PlanVersionEntity approvedVersion = PlanVersionEntity.builder()
                    .id(20L).planId(100L).status(PlanVersionStatus.VALIDATED).build();
            when(versionRepository.findById(20L)).thenReturn(Optional.of(approvedVersion));

            // plan.getVersion() is 1L, caller provides expectedPlanVersion = 0L -> Conflict!
            assertThatThrownBy(() -> governanceService.activateApprovedVersion(100L, 20L, 0L, "admin@hyrrapp.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Plan configuration conflict");
        }
    }

    @Nested
    @DisplayName("5. Safe Rollback & Historical Restoration Protocol")
    class RollbackAndRestorationTests {

        @Test
        @DisplayName("Historical restoration generates a new forward draft replicating past snapshot without mutating history")
        void testSafeRollbackCreatesForwardDraft() {
            // Plan currently has Version 2 active, and historical Version 1
            PlanVersionEntity v2Active = PlanVersionEntity.builder()
                    .id(20L)
                    .planId(100L)
                    .versionNumber(2)
                    .status(PlanVersionStatus.PUBLISHED)
                    .featureLimitsJson("{\"candidate.applications.submission\":{\"limit\":200}}")
                    .build();

            when(versionRepository.findById(10L)).thenReturn(Optional.of(activeVersion1));
            when(versionRepository.findFirstByPlanIdOrderByVersionNumberDesc(100L)).thenReturn(Optional.of(v2Active));

            when(versionRepository.save(any(PlanVersionEntity.class))).thenAnswer(inv -> {
                PlanVersionEntity e = inv.getArgument(0);
                if (e.getId() == null) e.setId(30L);
                return e;
            });

            PlanVersionDto restored = governanceService.restoreHistoricalVersion(100L, 10L, "Rollback to stable v1 limits", "ops@hyrrapp.com");

            assertThat(restored).isNotNull();

            // Verify a forward draft is saved with versionNumber 3
            ArgumentCaptor<PlanVersionEntity> draftCaptor = ArgumentCaptor.forClass(PlanVersionEntity.class);
            verify(versionRepository, atLeastOnce()).save(draftCaptor.capture());
            PlanVersionEntity newDraft = draftCaptor.getValue();

            assertThat(newDraft.getVersionNumber()).isEqualTo(3);
            assertThat(newDraft.getStatus()).isEqualTo(PlanVersionStatus.VALIDATED);
            assertThat(newDraft.getChangeSummary()).contains("Restored from Version 1");
            assertThat(newDraft.getFeatureLimitsJson()).isEqualTo(activeVersion1.getFeatureLimitsJson());

            // Historical Version 1 was NEVER mutated or deleted
            assertThat(activeVersion1.getStatus()).isEqualTo(PlanVersionStatus.PUBLISHED);
        }
    }
}

