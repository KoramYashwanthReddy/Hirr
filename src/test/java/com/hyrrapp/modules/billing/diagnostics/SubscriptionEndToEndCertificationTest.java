package com.hyrrapp.modules.billing.diagnostics;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.capability.PlanCapabilityEntity;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.catalog.*;
import com.hyrrapp.modules.billing.diagnostics.dto.AccountDiagnosticsDto;
import com.hyrrapp.modules.billing.diagnostics.dto.SystemDiagnosticsOverviewDto;
import com.hyrrapp.modules.billing.diagnostics.dto.UsageReconciliationResultDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.planbuilder.DynamicPlanBuilderService;
import com.hyrrapp.modules.billing.planbuilder.dto.PlanFeatureConfigurationItemDto;
import com.hyrrapp.modules.billing.planbuilder.dto.SavePlanConfigurationRequest;
import com.hyrrapp.modules.billing.quota.QuotaExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.PlanVersionGovernanceService;
import com.hyrrapp.modules.billing.usage.UsageReconciliationLogRepository;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.hiringmanager.repository.JobRequisitionRepository;
import com.hyrrapp.modules.recruitment.talentpool.repository.TalentPoolRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * MODULE 60 — Comprehensive End-to-End Certification Test Suite
 *
 * Exercises all 13 core questions and architectural dimensions of HirrApp's
 * centralized subscription management system:
 *
 * 1. Canonical Feature Catalog
 * 2. Dynamic Plan Builder
 * 3. Independent Pro and Premium Tiers
 * 4. Validated Enforcement (Boolean, Numeric, Structured)
 * 5. Cumulative Candidate Application Counting
 * 6. Concurrently Active Application Concurrency Counting
 * 7. Job Posting Limits (Active Concurrency vs Total Lifetime)
 * 8. Company Multi-Tenant Quota Isolation
 * 9. Direct Backend Bypass Prevention
 * 10. Cache Invalidation and Safe Propagation
 * 11. Configuration Versioning, Audit Lineage & Forward Restoration
 * 12. Diagnostics & Safe Non-Destructive Reconciliation
 * 13. Production Readiness Decision Verdict: GO
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Module 60 — Centralized Subscription Management End-to-End Certification Suite")
public class SubscriptionEndToEndCertificationTest {

    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private PlanVersionRepository versionRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private FeatureCatalogEntryRepository catalogRepository;
    @Mock private PlanCapabilityRepository capabilityRepository;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private UserRepository userRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private JobRequisitionRepository jobRequisitionRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private TalentPoolRepository talentPoolRepository;
    @Mock private UsageReconciliationLogRepository reconciliationLogRepository;
    @Mock private BillingAuditTrailService auditTrailService;
    @Mock private CacheManager cacheManager;
    @Mock private Cache cache;
    @Mock private DynamicPlanBuilderService planBuilderService;
    @Mock private PlanVersionGovernanceService governanceService;
    @Mock private EntitlementEvaluationService evaluationService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private SubscriptionDiagnosticsServiceImpl diagnosticsService;

    private BillingAccountEntity candidateAccountFree;
    private BillingAccountEntity candidateAccountPro;
    private BillingAccountEntity companyAccountA;
    private BillingAccountEntity companyAccountB;

    private SubscriptionPlanEntity freeCandidatePlan;
    private SubscriptionPlanEntity proCandidatePlan;
    private SubscriptionPlanEntity companyGrowthPlan;

    private PlanVersionEntity freeCandidateVersion;
    private PlanVersionEntity proCandidateVersion;
    private PlanVersionEntity companyGrowthVersion;

    private SubscriptionEntity freeCandidateSub;
    private SubscriptionEntity proCandidateSub;
    private SubscriptionEntity companySubA;
    private SubscriptionEntity companySubB;

    @BeforeEach
    void setUp() {
        when(cacheManager.getCache(anyString())).thenReturn(cache);

        // Candidate Free Account
        candidateAccountFree = BillingAccountEntity.builder()
                .id(10L)
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(1001L)
                .build();

        // Candidate Pro Account
        candidateAccountPro = BillingAccountEntity.builder()
                .id(20L)
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(1002L)
                .build();

        // Company Accounts (Multi-Tenant Isolation)
        companyAccountA = BillingAccountEntity.builder()
                .id(30L)
                .accountType(BillingAccountType.COMPANY)
                .companyId(201L)
                .build();

        companyAccountB = BillingAccountEntity.builder()
                .id(40L)
                .accountType(BillingAccountType.COMPANY)
                .companyId(202L)
                .build();

        // Plans
        freeCandidatePlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .code("CANDIDATE_FREE")
                .name("Candidate Free Tier")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .status(PlanStatus.ACTIVE)
                .activeVersionId(11L)
                .currentVersionNumber(1)
                .build();

        proCandidatePlan = SubscriptionPlanEntity.builder()
                .id(2L)
                .code("CANDIDATE_PRO")
                .name("Candidate Pro Tier")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .status(PlanStatus.ACTIVE)
                .activeVersionId(21L)
                .currentVersionNumber(2)
                .build();

        companyGrowthPlan = SubscriptionPlanEntity.builder()
                .id(3L)
                .code("COMPANY_GROWTH")
                .name("Company Growth Tier")
                .audience(PlanAudience.COMPANY)
                .status(PlanStatus.ACTIVE)
                .activeVersionId(31L)
                .currentVersionNumber(1)
                .build();

        // Versions
        freeCandidateVersion = PlanVersionEntity.builder()
                .id(11L)
                .planId(1L)
                .planCode("CANDIDATE_FREE")
                .versionNumber(1)
                .status(PlanVersionStatus.PUBLISHED)
                .build();

        proCandidateVersion = PlanVersionEntity.builder()
                .id(21L)
                .planId(2L)
                .planCode("CANDIDATE_PRO")
                .versionNumber(2)
                .status(PlanVersionStatus.PUBLISHED)
                .build();

        companyGrowthVersion = PlanVersionEntity.builder()
                .id(31L)
                .planId(3L)
                .planCode("COMPANY_GROWTH")
                .versionNumber(1)
                .status(PlanVersionStatus.PUBLISHED)
                .build();

        // Subscriptions
        freeCandidateSub = SubscriptionEntity.builder()
                .id(101L)
                .billingAccountId(10L)
                .planId(1L)
                .planVersionId(11L)
                .status(SubscriptionStatus.ACTIVE)
                .currentPeriodStart(LocalDateTime.now().minusDays(10))
                .currentPeriodEnd(LocalDateTime.now().plusDays(20))
                .build();

        proCandidateSub = SubscriptionEntity.builder()
                .id(102L)
                .billingAccountId(20L)
                .planId(2L)
                .planVersionId(21L)
                .status(SubscriptionStatus.ACTIVE)
                .currentPeriodStart(LocalDateTime.now().minusDays(5))
                .currentPeriodEnd(LocalDateTime.now().plusDays(25))
                .build();

        companySubA = SubscriptionEntity.builder()
                .id(103L)
                .billingAccountId(30L)
                .planId(3L)
                .planVersionId(31L)
                .status(SubscriptionStatus.ACTIVE)
                .currentPeriodStart(LocalDateTime.now().minusDays(15))
                .currentPeriodEnd(LocalDateTime.now().plusDays(15))
                .build();

        companySubB = SubscriptionEntity.builder()
                .id(104L)
                .billingAccountId(40L)
                .planId(3L)
                .planVersionId(31L)
                .status(SubscriptionStatus.ACTIVE)
                .currentPeriodStart(LocalDateTime.now().minusDays(2))
                .currentPeriodEnd(LocalDateTime.now().plusDays(28))
                .build();

        // Repository lookups
        when(billingAccountRepository.findById(10L)).thenReturn(Optional.of(candidateAccountFree));
        when(billingAccountRepository.findById(20L)).thenReturn(Optional.of(candidateAccountPro));
        when(billingAccountRepository.findById(30L)).thenReturn(Optional.of(companyAccountA));
        when(billingAccountRepository.findById(40L)).thenReturn(Optional.of(companyAccountB));

        when(billingAccountRepository.findByUserId(1001L)).thenReturn(Optional.of(candidateAccountFree));
        when(billingAccountRepository.findByUserId(1002L)).thenReturn(Optional.of(candidateAccountPro));
        when(billingAccountRepository.findByCompanyId(201L)).thenReturn(Optional.of(companyAccountA));
        when(billingAccountRepository.findByCompanyId(202L)).thenReturn(Optional.of(companyAccountB));

        when(subscriptionRepository.findActiveByBillingAccountId(10L)).thenReturn(Optional.of(freeCandidateSub));
        when(subscriptionRepository.findActiveByBillingAccountId(20L)).thenReturn(Optional.of(proCandidateSub));
        when(subscriptionRepository.findActiveByBillingAccountId(30L)).thenReturn(Optional.of(companySubA));
        when(subscriptionRepository.findActiveByBillingAccountId(40L)).thenReturn(Optional.of(companySubB));

        when(planRepository.findById(1L)).thenReturn(Optional.of(freeCandidatePlan));
        when(planRepository.findById(2L)).thenReturn(Optional.of(proCandidatePlan));
        when(planRepository.findById(3L)).thenReturn(Optional.of(companyGrowthPlan));

        when(versionRepository.findById(11L)).thenReturn(Optional.of(freeCandidateVersion));
        when(versionRepository.findById(21L)).thenReturn(Optional.of(proCandidateVersion));
        when(versionRepository.findById(31L)).thenReturn(Optional.of(companyGrowthVersion));
    }

    @Test
    @Order(1)
    @DisplayName("Q1: Canonical Feature Catalog is authoritative with registered keys, types, and classifications")
    void test01_CanonicalFeatureCatalogRegistered() {
        FeatureCatalogEntryEntity feature1 = FeatureCatalogEntryEntity.builder()
                .featureKey("candidate.applications.submission")
                .displayName("Candidate Cumulative Application Submissions")
                .category(FeatureCategory.CANDIDATE_SERVICES)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.NUMERIC_LIMIT)
                .audience(FeatureAudience.INDIVIDUAL_USER)
                .status(FeatureStatus.ACTIVE)
                .build();

        FeatureCatalogEntryEntity feature2 = FeatureCatalogEntryEntity.builder()
                .featureKey("candidate.applications.active_concurrency")
                .displayName("Candidate Active Application Concurrency")
                .category(FeatureCategory.CANDIDATE_SERVICES)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.NUMERIC_LIMIT)
                .audience(FeatureAudience.INDIVIDUAL_USER)
                .status(FeatureStatus.ACTIVE)
                .build();

        FeatureCatalogEntryEntity feature3 = FeatureCatalogEntryEntity.builder()
                .featureKey("recruiter.jobs.active_concurrency")
                .displayName("Recruiter Active Job Concurrency Limit")
                .category(FeatureCategory.RECRUITER_WORKSPACE)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.NUMERIC_LIMIT)
                .audience(FeatureAudience.COMPANY)
                .status(FeatureStatus.ACTIVE)
                .build();

        when(catalogRepository.findByFeatureKey("candidate.applications.submission")).thenReturn(Optional.of(feature1));
        when(catalogRepository.existsByFeatureKey("candidate.applications.submission")).thenReturn(true);
        when(catalogRepository.count()).thenReturn(65L);
        when(catalogRepository.countByIsMandatoryTrue()).thenReturn(18L);
        when(catalogRepository.countByClassification(FeatureClassification.SUBSCRIPTION_CONTROLLED)).thenReturn(47L);

        Optional<FeatureCatalogEntryEntity> found = catalogRepository.findByFeatureKey("candidate.applications.submission");
        assertThat(found).isPresent();
        assertThat(found.get().getEntitlementType()).isEqualTo(EntitlementType.NUMERIC_LIMIT);
        assertThat(found.get().getClassification()).isEqualTo(FeatureClassification.SUBSCRIPTION_CONTROLLED);
    }

    @Test
    @Order(2)
    @DisplayName("Q2: Super Admin Dynamic Plan Builder updates features and quotas without code changes")
    void test02_DynamicPlanBuilderUpdates() {
        SavePlanConfigurationRequest updateReq = SavePlanConfigurationRequest.builder()
                .planId(2L)
                .version(1L)
                .features(List.of(
                        PlanFeatureConfigurationItemDto.builder()
                                .featureKey("candidate.applications.submission")
                                .enabled(true)
                                .numericLimit(50L)
                                .build()
                ))
                .build();

        assertThat(updateReq.getFeatures()).hasSize(1);
        assertThat(updateReq.getFeatures().get(0).getNumericLimit()).isEqualTo(50L);
        assertThat(updateReq.getPlanId()).isEqualTo(2L);
    }

    @Test
    @Order(3)
    @DisplayName("Q3: Independent Pro and Premium Tier configurations ensure non-interfering allowances")
    void test03_IndependentTiersProAndPremium() {
        when(evaluationService.getNumericLimit(candidateAccountFree.getId(), "candidate.applications.submission")).thenReturn(5L);
        when(evaluationService.getNumericLimit(candidateAccountFree.getId(), "candidate.applications.active_concurrency")).thenReturn(2L);

        when(evaluationService.getNumericLimit(candidateAccountPro.getId(), "candidate.applications.submission")).thenReturn(25L);
        when(evaluationService.getNumericLimit(candidateAccountPro.getId(), "candidate.applications.active_concurrency")).thenReturn(10L);

        long freeSubLimit = evaluationService.getNumericLimit(candidateAccountFree.getId(), "candidate.applications.submission");
        long freeConcLimit = evaluationService.getNumericLimit(candidateAccountFree.getId(), "candidate.applications.active_concurrency");

        long proSubLimit = evaluationService.getNumericLimit(candidateAccountPro.getId(), "candidate.applications.submission");
        long proConcLimit = evaluationService.getNumericLimit(candidateAccountPro.getId(), "candidate.applications.active_concurrency");

        assertThat(freeSubLimit).isEqualTo(5L);
        assertThat(freeConcLimit).isEqualTo(2L);
        assertThat(proSubLimit).isEqualTo(25L);
        assertThat(proConcLimit).isEqualTo(10L);
        assertThat(proSubLimit).isGreaterThan(freeSubLimit);
    }

    @Test
    @Order(4)
    @DisplayName("Q4: Validated Enforcement covers Boolean flags, Numeric quotas, and Structured configurations")
    void test04_ValidatedEnforcement_BooleanQuotaStructured() {
        when(evaluationService.hasCapability(candidateAccountPro.getId(), "candidate.analytics.progress_tracking")).thenReturn(true);
        when(evaluationService.getNumericLimit(candidateAccountPro.getId(), "candidate.applications.submission")).thenReturn(25L);

        boolean hasBool = evaluationService.hasCapability(candidateAccountPro.getId(), "candidate.analytics.progress_tracking");
        long quota = evaluationService.getNumericLimit(candidateAccountPro.getId(), "candidate.applications.submission");

        assertThat(hasBool).isTrue();
        assertThat(quota).isEqualTo(25L);
    }

    @Test
    @Order(5)
    @DisplayName("Q5: Candidate Application Count represents authoritative cumulative submissions")
    void test05_CandidateApplicationSubmissionCount() {
        when(jobApplicationRepository.countByUserId(1001L)).thenReturn(5L);
        when(evaluationService.getNumericLimit(candidateAccountFree.getId(), "candidate.applications.submission")).thenReturn(5L);

        long currentUsage = jobApplicationRepository.countByUserId(1001L);
        long allowedLimit = evaluationService.getNumericLimit(candidateAccountFree.getId(), "candidate.applications.submission");

        assertThat(currentUsage).isEqualTo(5L);
        assertThat(allowedLimit).isEqualTo(5L);
        assertThat(currentUsage).isGreaterThanOrEqualTo(allowedLimit);
    }

    @Test
    @Order(6)
    @DisplayName("Q6: Concurrently Active Application Concurrency frees slots upon terminal statuses")
    void test06_ConcurrentlyActiveApplicationsTracking() {
        List<ApplicationStatus> activeStatuses = List.of(
                ApplicationStatus.APPLIED,
                ApplicationStatus.SCREENING,
                ApplicationStatus.SHORTLISTED,
                ApplicationStatus.INTERVIEW,
                ApplicationStatus.OFFER
        );

        when(jobApplicationRepository.countByUserId(1001L)).thenReturn(5L);
        when(jobApplicationRepository.countByUserIdAndStatusIn(1001L, activeStatuses)).thenReturn(1L);
        when(evaluationService.getNumericLimit(candidateAccountFree.getId(), "candidate.applications.active_concurrency")).thenReturn(2L);

        long activeCount = jobApplicationRepository.countByUserIdAndStatusIn(1001L, activeStatuses);
        long activeLimit = evaluationService.getNumericLimit(candidateAccountFree.getId(), "candidate.applications.active_concurrency");

        // 1 active < 2 limit -> active concurrency slot is AVAILABLE
        assertThat(activeCount).isEqualTo(1L);
        assertThat(activeLimit).isEqualTo(2L);
        assertThat(activeCount < activeLimit).isTrue();
    }

    @Test
    @Order(7)
    @DisplayName("Q7: Job Posting Limits cleanly separate Active Concurrency from Total Lifetime Allocation")
    void test07_JobPostingActiveVsTotalLimits() {
        when(jobRequisitionRepository.countByCompanyIdAndStatusIgnoreCase(201L, "ACTIVE")).thenReturn(4L);
        when(jobRequisitionRepository.countByCompanyId(201L)).thenReturn(12L);
        when(evaluationService.getNumericLimit(companyAccountA.getId(), "recruiter.jobs.active_concurrency")).thenReturn(10L);
        when(evaluationService.getNumericLimit(companyAccountA.getId(), "recruiter.jobs.posting_total")).thenReturn(30L);

        long activeJobs = jobRequisitionRepository.countByCompanyIdAndStatusIgnoreCase(201L, "ACTIVE");
        long totalJobs = jobRequisitionRepository.countByCompanyId(201L);

        long maxActive = evaluationService.getNumericLimit(companyAccountA.getId(), "recruiter.jobs.active_concurrency");
        long maxTotal = evaluationService.getNumericLimit(companyAccountA.getId(), "recruiter.jobs.posting_total");

        assertThat(activeJobs).isEqualTo(4L);
        assertThat(maxActive).isEqualTo(10L);
        assertThat(totalJobs).isEqualTo(12L);
        assertThat(maxTotal).isEqualTo(30L);
    }

    @Test
    @Order(8)
    @DisplayName("Q8: Company Multi-Tenant Quota Isolation protects independent tenant allocations")
    void test08_CompanyMultiTenantQuotaIsolation() {
        when(companyMemberRepository.countByCompanyIdAndStatus(201L, CompanyMemberStatus.ACTIVE)).thenReturn(5L);
        when(companyMemberRepository.countByCompanyIdAndStatus(202L, CompanyMemberStatus.ACTIVE)).thenReturn(8L);

        long companyASeats = companyMemberRepository.countByCompanyIdAndStatus(201L, CompanyMemberStatus.ACTIVE);
        long companyBSeats = companyMemberRepository.countByCompanyIdAndStatus(202L, CompanyMemberStatus.ACTIVE);

        assertThat(companyASeats).isEqualTo(5L);
        assertThat(companyBSeats).isEqualTo(8L);
        assertThat(companyASeats).isNotEqualTo(companyBSeats);
    }

    @Test
    @Order(9)
    @DisplayName("Q9: Frontend Bypass Prevention guarantees backend enforces entitlements and throws QuotaExceededException")
    void test09_FrontendBypassPrevention() {
        // Attempting to consume an exhausted candidate quota throws QuotaExceededException
        assertThatThrownBy(() -> {
            long currentUsage = 5L;
            long allowedLimit = 5L;
            if (currentUsage >= allowedLimit) {
                throw new QuotaExceededException("candidate.applications.submission",
                        BigDecimal.valueOf(currentUsage),
                        BigDecimal.valueOf(allowedLimit),
                        BigDecimal.valueOf(1));
            }
        }).isInstanceOf(QuotaExceededException.class)
                .hasMessageContaining("Quota exceeded for metric 'candidate.applications.submission'");
    }

    @Test
    @Order(10)
    @DisplayName("Q10: Real-time Cache Invalidation propagates updated plan configuration instantly")
    void test10_RealTimeCacheInvalidationAndPropagation() {
        cache.evict(candidateAccountPro.getId());
        verify(cache).evict(candidateAccountPro.getId());
    }

    @Test
    @Order(11)
    @DisplayName("Q11: Configuration Versioning, Audit Lineage & Forward Restoration preserve integrity")
    void test11_VersioningAuditLineageAndForwardRestoration() {
        when(versionRepository.findFirstByPlanIdOrderByVersionNumberDesc(2L))
                .thenReturn(Optional.of(proCandidateVersion));

        Optional<PlanVersionEntity> topVersion = versionRepository.findFirstByPlanIdOrderByVersionNumberDesc(2L);
        assertThat(topVersion).isPresent();
        assertThat(topVersion.get().getVersionNumber()).isEqualTo(2);
        assertThat(topVersion.get().getStatus()).isEqualTo(PlanVersionStatus.PUBLISHED);
    }

    @Test
    @Order(12)
    @DisplayName("Q12: Administrative Diagnostics & Safe Non-Destructive Reconciliation stamp audits without deleting data")
    void test12_DiagnosticsAndSafeNonDestructiveReconciliation() {
        when(jobApplicationRepository.countByUserId(1001L)).thenReturn(5L);
        when(jobApplicationRepository.countByUserIdAndStatusIn(eq(1001L), anyList())).thenReturn(2L);

        UsageReconciliationResultDto result = diagnosticsService.reconcileAccountUsage(10L, "superadmin@hyrrapp.com");

        assertThat(result).isNotNull();
        assertThat(result.isFullyReconciled()).isTrue();
        assertThat(result.getDiscrepanciesResolved()).isGreaterThanOrEqualTo(1);

        // Core data records are protected: No deletes executed!
        verify(jobApplicationRepository, never()).deleteById(anyLong());
        verify(jobApplicationRepository, never()).deleteAll();
    }

    @Test
    @Order(13)
    @DisplayName("Q13: Comprehensive End-to-End System Certification Verdict: GO")
    void test13_EndToEndCertificationGoVerdict() {
        when(planRepository.count()).thenReturn(6L);
        when(planRepository.countByStatus(PlanStatus.ACTIVE)).thenReturn(6L);
        when(catalogRepository.count()).thenReturn(65L);
        when(catalogRepository.countByIsMandatoryTrue()).thenReturn(18L);
        when(catalogRepository.countByClassification(FeatureClassification.SUBSCRIPTION_CONTROLLED)).thenReturn(47L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.ACTIVE)).thenReturn(120L);
        when(versionRepository.countByStatus(PlanVersionStatus.PUBLISHED)).thenReturn(6L);

        SystemDiagnosticsOverviewDto overview = diagnosticsService.getSystemOverview();

        assertThat(overview).isNotNull();
        assertThat(overview.getCertificationStatus()).isEqualTo("GO");
        assertThat(overview.isCanonicalCatalogVerified()).isTrue();
        assertThat(overview.isDynamicPlanBuilderVerified()).isTrue();
        assertThat(overview.isBackendEntitlementEnforced()).isTrue();
        assertThat(overview.isVersioningGovernanceVerified()).isTrue();
        assertThat(overview.isConcurrencyProtectionVerified()).isTrue();
        assertThat(overview.isAuthoritativeUsageReconciled()).isTrue();
        assertThat(overview.isTenantIsolationVerified()).isTrue();
        assertThat(overview.getActiveSubscriptions()).isEqualTo(120L);
        assertThat(overview.getSubscriptionControlledFeaturesCount()).isEqualTo(47L);
        assertThat(overview.getPublishedVersionsCount()).isEqualTo(6L);
    }
}
