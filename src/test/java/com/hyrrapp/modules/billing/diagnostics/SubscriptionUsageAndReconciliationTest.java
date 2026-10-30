package com.hyrrapp.modules.billing.diagnostics;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.catalog.FeatureCatalogEntryRepository;
import com.hyrrapp.modules.billing.diagnostics.dto.AccountDiagnosticsDto;
import com.hyrrapp.modules.billing.diagnostics.dto.UsageReconciliationResultDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.usage.UsageReconciliationLogEntity;
import com.hyrrapp.modules.billing.usage.UsageReconciliationLogRepository;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.hiringmanager.repository.JobRequisitionRepository;
import com.hyrrapp.modules.recruitment.talentpool.repository.TalentPoolRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 60 — Subscription Usage Accuracy & Safe Non-Destructive Reconciliation")
public class SubscriptionUsageAndReconciliationTest {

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
    @Mock private EntitlementEvaluationService evaluationService;
    @Mock private BillingAuditTrailService auditTrailService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private SubscriptionDiagnosticsServiceImpl diagnosticsService;

    private BillingAccountEntity candidateAccount;
    private BillingAccountEntity companyAccount;
    private SubscriptionEntity candidateSub;
    private SubscriptionPlanEntity proPlan;

    @BeforeEach
    void setUp() {
        candidateAccount = BillingAccountEntity.builder()
                .id(1L)
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(101L)
                .build();

        companyAccount = BillingAccountEntity.builder()
                .id(2L)
                .accountType(BillingAccountType.COMPANY)
                .companyId(50L)
                .build();

        proPlan = SubscriptionPlanEntity.builder()
                .id(10L)
                .code("PRO_MONTHLY")
                .name("Candidate Pro Plan")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .status(PlanStatus.ACTIVE)
                .activeVersionId(100L)
                .currentVersionNumber(1)
                .build();

        candidateSub = SubscriptionEntity.builder()
                .id(501L)
                .billingAccountId(1L)
                .planId(10L)
                .planVersionId(100L)
                .status(SubscriptionStatus.ACTIVE)
                .build();

        when(billingAccountRepository.findById(1L)).thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findById(2L)).thenReturn(Optional.of(companyAccount));
        when(billingAccountRepository.findAll()).thenReturn(List.of(candidateAccount, companyAccount));

        when(subscriptionRepository.findActiveByBillingAccountId(1L)).thenReturn(Optional.of(candidateSub));
        when(planRepository.findById(10L)).thenReturn(Optional.of(proPlan));

        when(userRepository.findById(101L)).thenReturn(Optional.of(User.builder().id(101L).email("candidate@example.com").build()));

        when(evaluationService.getNumericLimit(eq(1L), eq("candidate.applications.submission"))).thenReturn(25L);
        when(evaluationService.getNumericLimit(eq(1L), eq("candidate.applications.active_concurrency"))).thenReturn(5L);

        when(evaluationService.getNumericLimit(eq(2L), eq("recruiter.jobs.active_concurrency"))).thenReturn(10L);
        when(evaluationService.getNumericLimit(eq(2L), eq("recruiter.jobs.posting_total"))).thenReturn(30L);
        when(evaluationService.getNumericLimit(eq(2L), eq("recruiter.seats.team_capacity"))).thenReturn(5L);
        when(evaluationService.getNumericLimit(eq(2L), eq("recruiter.talent_pools.basic"))).thenReturn(3L);
    }

    @Test
    @DisplayName("Candidate application usage correctly distinguishes cumulative submitted from active concurrency")
    void testCandidateCumulativeVsConcurrentApplicationUsage() {
        // Candidate submitted 8 total applications
        when(jobApplicationRepository.countByUserId(101L)).thenReturn(8L);

        // Of those 8, only 3 are in active stages (APPLIED, SCREENING, SHORTLISTED, INTERVIEW, OFFER)
        when(jobApplicationRepository.countByUserIdAndStatusIn(eq(101L), anyList())).thenReturn(3L);

        AccountDiagnosticsDto diag = diagnosticsService.getAccountDiagnostics(1L);

        assertThat(diag).isNotNull();
        assertThat(diag.getAuthoritativeUsage().get("candidate.applications.submission")).isEqualTo(8L);
        assertThat(diag.getAuthoritativeUsage().get("candidate.applications.active_concurrency")).isEqualTo(3L);

        // Remaining allowance: 25 - 8 = 17 cumulative submissions remaining
        assertThat(diag.getRemainingAllowances().get("candidate.applications.submission")).isEqualTo(17L);

        // Remaining concurrency: 5 - 3 = 2 active application slots remaining
        assertThat(diag.getRemainingAllowances().get("candidate.applications.active_concurrency")).isEqualTo(2L);
    }

    @Test
    @DisplayName("Company job posting usage correctly separates active concurrency from total postings")
    void testCompanyJobPostingUsageSeparation() {
        when(jobRequisitionRepository.countByCompanyIdAndStatusIgnoreCase(50L, "ACTIVE")).thenReturn(4L);
        when(jobRequisitionRepository.countByCompanyId(50L)).thenReturn(12L);
        when(companyMemberRepository.countByCompanyIdAndStatus(50L, CompanyMemberStatus.ACTIVE)).thenReturn(3L);
        when(talentPoolRepository.countByCompanyId(50L)).thenReturn(2L);

        AccountDiagnosticsDto diag = diagnosticsService.getAccountDiagnostics(2L);

        assertThat(diag).isNotNull();
        assertThat(diag.getAuthoritativeUsage().get("recruiter.jobs.active_concurrency")).isEqualTo(4L);
        assertThat(diag.getAuthoritativeUsage().get("recruiter.jobs.posting_total")).isEqualTo(12L);
        assertThat(diag.getAuthoritativeUsage().get("recruiter.seats.team_capacity")).isEqualTo(3L);
        assertThat(diag.getAuthoritativeUsage().get("recruiter.talent_pools.basic")).isEqualTo(2L);

        // Remaining allowances:
        // Active jobs: 10 - 4 = 6 remaining active slots
        assertThat(diag.getRemainingAllowances().get("recruiter.jobs.active_concurrency")).isEqualTo(6L);
        // Total jobs: 30 - 12 = 18 remaining total job postings
        assertThat(diag.getRemainingAllowances().get("recruiter.jobs.posting_total")).isEqualTo(18L);
    }

    @Test
    @DisplayName("Authoritative usage reconciliation logs discrepancies non-destructively without mutating core records")
    void testSafeUsageReconciliationNonDestructive() {
        when(jobApplicationRepository.countByUserId(101L)).thenReturn(14L);
        when(jobApplicationRepository.countByUserIdAndStatusIn(eq(101L), anyList())).thenReturn(4L);

        UsageReconciliationResultDto result = diagnosticsService.reconcileAccountUsage(1L, "superadmin@hyrrapp.com");

        assertThat(result).isNotNull();
        assertThat(result.isFullyReconciled()).isTrue();
        assertThat(result.getDiscrepanciesResolved()).isGreaterThanOrEqualTo(1);

        // Verify reconciliation log was persisted
        ArgumentCaptor<UsageReconciliationLogEntity> logCaptor = ArgumentCaptor.forClass(UsageReconciliationLogEntity.class);
        verify(reconciliationLogRepository).save(logCaptor.capture());
        UsageReconciliationLogEntity savedLog = logCaptor.getValue();

        assertThat(savedLog.getBillingAccountId()).isEqualTo(1L);
        assertThat(savedLog.getMetricKey()).isEqualTo("candidate.applications.submission");
        assertThat(savedLog.getStatus()).isEqualTo("RESOLVED");
        assertThat(savedLog.getActualQuantity()).isEqualByComparingTo("14.0000");

        // Ground-truth integrity: No delete queries were invoked against JobApplicationRepository!
        verify(jobApplicationRepository, never()).deleteById(anyLong());
        verify(jobApplicationRepository, never()).deleteAll();
    }

    @Test
    @DisplayName("Platform-wide reconciliation sweep checks all billing accounts safely")
    void testPlatformWideReconciliationSweep() {
        when(jobApplicationRepository.countByUserId(101L)).thenReturn(5L);
        when(jobApplicationRepository.countByUserIdAndStatusIn(eq(101L), anyList())).thenReturn(2L);

        when(jobRequisitionRepository.countByCompanyIdAndStatusIgnoreCase(50L, "ACTIVE")).thenReturn(2L);
        when(jobRequisitionRepository.countByCompanyId(50L)).thenReturn(5L);
        when(companyMemberRepository.countByCompanyIdAndStatus(50L, CompanyMemberStatus.ACTIVE)).thenReturn(2L);
        when(talentPoolRepository.countByCompanyId(50L)).thenReturn(1L);

        UsageReconciliationResultDto sweepResult = diagnosticsService.reconcileAllActiveAccounts("scheduler@hyrrapp.internal");

        assertThat(sweepResult).isNotNull();
        assertThat(sweepResult.getTotalAccountsChecked()).isEqualTo(2);
        assertThat(sweepResult.isFullyReconciled()).isTrue();
        assertThat(sweepResult.getDetails()).anyMatch(d -> d.contains("Completed authoritative sweep"));
    }
}
