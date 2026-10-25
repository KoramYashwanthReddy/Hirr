package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.seat.SeatAllocationStatus;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository;
import com.hyrrapp.modules.billing.workspace.WorkspaceUsageController;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaRequest;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaResponse;
import com.hyrrapp.modules.billing.workspace.dto.WorkspaceFeatureQuotaDto;
import com.hyrrapp.modules.billing.workspace.dto.WorkspaceUsageSummaryDto;
import com.hyrrapp.modules.billing.workspace.impl.WorkspaceUsageServiceImpl;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 35: Premium & Pro UI Integration End-to-End Contract Tests")
public class PremiumAndProUiIntegrationTest {

    @Mock private UserRepository userRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private CompanySeatAllocationRepository seatAllocationRepository;
    @Mock private UsageMeteringService usageMeteringService;
    @Mock private EntitlementEvaluationService evaluationService;
    @Mock private FeatureEntitlementMatrixService matrixService;

    private WorkspaceUsageServiceImpl workspaceUsageService;
    private WorkspaceUsageController workspaceUsageController;

    private User candidateUser;
    private User companyOwnerUser;
    private User recruiterUser;
    private Company activeCompany;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal companyOwnerPrincipal;
    private UserPrincipal recruiterPrincipal;

    private SubscriptionPlanEntity companyFreePlan;
    private SubscriptionPlanEntity candidateFreePlan;

    @BeforeEach
    void setUp() {
        workspaceUsageService = new WorkspaceUsageServiceImpl(
                userRepository,
                companyRepository,
                companyMemberRepository,
                billingAccountRepository,
                subscriptionRepository,
                planRepository,
                jobPostingRepository,
                seatAllocationRepository,
                usageMeteringService,
                evaluationService,
                matrixService
        );

        workspaceUsageController = new WorkspaceUsageController(workspaceUsageService);

        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .name("Alex Candidate")
                .firstName("Alex")
                .lastName("Candidate")
                .role(Role.USER)
                .enabled(true)
                .build();
        candidatePrincipal = UserPrincipal.create(candidateUser);

        activeCompany = Company.builder()
                .id(501L)
                .name("Acme Corporation")
                .build();

        companyOwnerUser = User.builder()
                .id(201L)
                .email("owner@acme.com")
                .name("Oscar Owner")
                .firstName("Oscar")
                .lastName("Owner")
                .role(Role.COMPANY_OWNER)
                .enabled(true)
                .build();
        companyOwnerPrincipal = UserPrincipal.create(companyOwnerUser);

        recruiterUser = User.builder()
                .id(301L)
                .email("recruiter@acme.com")
                .name("Rachel Recruiter")
                .firstName("Rachel")
                .lastName("Recruiter")
                .role(Role.RECRUITER)
                .enabled(true)
                .build();
        recruiterPrincipal = UserPrincipal.create(recruiterUser);

        companyFreePlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .code("FREE")
                .name("Company Free")
                .audience(PlanAudience.COMPANY)
                .price(BigDecimal.ZERO)
                .build();

        candidateFreePlan = SubscriptionPlanEntity.builder()
                .id(10L)
                .code("FREE")
                .name("Candidate Free")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .price(BigDecimal.ZERO)
                .build();
    }

    @Test
    @DisplayName("Candidate Dashboard UI Contract: Verifies workspace usage structure for plan badge & quota list")
    void testCandidateDashboard_UiUsageStructure() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
        when(subscriptionRepository.findByUserIdAndStatus(101L, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.empty());

        ResponseEntity<ApiResponse<WorkspaceUsageSummaryDto>> response =
                workspaceUsageController.getWorkspaceUsage(null, candidatePrincipal);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().isSuccess());

        WorkspaceUsageSummaryDto summary = response.getBody().getData();
        assertNotNull(summary);
        assertEquals("PERSONAL", summary.getScopeType());
        assertEquals("FREE", summary.getPlanCode());
        assertFalse(summary.getQuotas().isEmpty());

        // Check Basic Applications Quota
        WorkspaceFeatureQuotaDto basicApps = summary.getQuotas().stream()
                .filter(q -> "BASIC_APPLICATIONS".equals(q.getFeatureCode()))
                .findFirst().orElse(null);
        assertNotNull(basicApps);
        assertTrue(basicApps.isEntitled());
        assertTrue(basicApps.isUnlimited());

        // Check Resume Parsing Quota
        WorkspaceFeatureQuotaDto parseQuota = summary.getQuotas().stream()
                .filter(q -> "RESUME_PARSING".equals(q.getFeatureCode()))
                .findFirst().orElse(null);
        assertNotNull(parseQuota);
        assertEquals(1L, parseQuota.getLimit());
        assertTrue(parseQuota.isEntitled());
    }

    @Test
    @DisplayName("Company Owner UI Contract: Returns accurate organization quotas for usage-limits.html & jobs.js")
    void testCompanyOwnerWorkspace_UiUsageStructure() {
        when(userRepository.findById(201L)).thenReturn(Optional.of(companyOwnerUser));
        when(companyRepository.findById(501L)).thenReturn(Optional.of(activeCompany));

        CompanyMember ownerMember = CompanyMember.builder()
                .id(2L)
                .company(activeCompany)
                .user(companyOwnerUser)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(501L, 201L)).thenReturn(Optional.of(ownerMember));

        // Company on Free Tier with 2 active jobs
        when(subscriptionRepository.findByCompanyIdAndStatus(501L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());
        when(jobPostingRepository.findByCompanyId(501L)).thenReturn(Collections.emptyList());
        when(seatAllocationRepository.findByCompanyIdAndStatus(501L, SeatAllocationStatus.ALLOCATED)).thenReturn(Collections.emptyList());

        ResponseEntity<ApiResponse<WorkspaceUsageSummaryDto>> response =
                workspaceUsageController.getWorkspaceUsage(501L, companyOwnerPrincipal);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());

        WorkspaceUsageSummaryDto summary = response.getBody().getData();
        assertNotNull(summary);
        assertEquals("COMPANY", summary.getScopeType());
        assertEquals(501L, summary.getScopeId());
        assertEquals("FREE", summary.getPlanCode());

        // Verify Active Job Postings Metric
        WorkspaceFeatureQuotaDto jobQuota = summary.getQuotas().stream()
                .filter(q -> "JOB_POSTINGS".equals(q.getFeatureCode()))
                .findFirst().orElse(null);
        assertNotNull(jobQuota);
        assertEquals(5L, jobQuota.getLimit());
        assertEquals(0L, jobQuota.getUsed());
        assertEquals(5L, jobQuota.getRemaining());

        // Verify Recruiter Seats Metric
        WorkspaceFeatureQuotaDto seatQuota = summary.getQuotas().stream()
                .filter(q -> "RECRUITER_SEATS".equals(q.getFeatureCode()))
                .findFirst().orElse(null);
        assertNotNull(seatQuota);
        assertEquals(1L, seatQuota.getLimit());
        assertEquals(0L, seatQuota.getUsed());
        assertEquals(1L, seatQuota.getRemaining());
    }

    @Test
    @DisplayName("Recruiter Dashboard UI Contract: Verifies quota visibility for recruiter role")
    void testRecruiterWorkspace_UiUsageStructure() {
        when(userRepository.findById(301L)).thenReturn(Optional.of(recruiterUser));
        when(companyRepository.findById(501L)).thenReturn(Optional.of(activeCompany));

        CompanyMember recruiterMember = CompanyMember.builder()
                .id(1L)
                .company(activeCompany)
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(501L, 301L)).thenReturn(Optional.of(recruiterMember));
        when(subscriptionRepository.findByCompanyIdAndStatus(501L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());
        when(jobPostingRepository.findByCompanyId(501L)).thenReturn(Collections.emptyList());
        when(seatAllocationRepository.findByCompanyIdAndStatus(501L, SeatAllocationStatus.ALLOCATED)).thenReturn(Collections.emptyList());

        ResponseEntity<ApiResponse<WorkspaceUsageSummaryDto>> response =
                workspaceUsageController.getWorkspaceUsage(501L, recruiterPrincipal);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        WorkspaceUsageSummaryDto summary = response.getBody().getData();
        assertNotNull(summary);
        assertEquals("COMPANY", summary.getScopeType());
        assertFalse(summary.getQuotas().isEmpty());
    }

    @Test
    @DisplayName("UI Feature Evaluation: Free tier company receives denied access and upgradeUrl metadata for Custom Branding")
    void testFeatureEvaluation_FreeTier_ProvidesUpgradeMetadata() {
        when(userRepository.findById(201L)).thenReturn(Optional.of(companyOwnerUser));

        FeatureAccessEvaluationDto evaluationMock = FeatureAccessEvaluationDto.builder()
                .featureCode("CUSTOM_BRANDING")
                .overallAllowed(false)
                .denialReason("Feature requires PRO plan tier or active custom branding addon")
                .build();
        when(matrixService.evaluateAccess(any(), eq("CUSTOM_BRANDING"), eq(501L), any(), any()))
                .thenReturn(evaluationMock);

        ResponseEntity<ApiResponse<FeatureAccessEvaluationDto>> response =
                workspaceUsageController.evaluateWorkspaceFeature("CUSTOM_BRANDING", 501L, companyOwnerPrincipal);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        FeatureAccessEvaluationDto eval = response.getBody().getData();
        assertNotNull(eval);
        assertFalse(eval.isOverallAllowed());
        assertNotNull(eval.getDenialReason());
        assertTrue(eval.getDenialReason().contains("PRO"));
    }

    @Test
    @DisplayName("UI Feature Evaluation: Pro tier company is granted access to Custom Branding")
    void testFeatureEvaluation_ProTier_AccessGranted() {
        when(userRepository.findById(201L)).thenReturn(Optional.of(companyOwnerUser));

        FeatureAccessEvaluationDto evaluationMock = FeatureAccessEvaluationDto.builder()
                .featureCode("CUSTOM_BRANDING")
                .overallAllowed(true)
                .denialReason(null)
                .build();
        when(matrixService.evaluateAccess(any(), eq("CUSTOM_BRANDING"), eq(501L), any(), any()))
                .thenReturn(evaluationMock);

        ResponseEntity<ApiResponse<FeatureAccessEvaluationDto>> response =
                workspaceUsageController.evaluateWorkspaceFeature("CUSTOM_BRANDING", 501L, companyOwnerPrincipal);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        FeatureAccessEvaluationDto eval = response.getBody().getData();
        assertNotNull(eval);
        assertTrue(eval.isOverallAllowed());
        assertNull(eval.getDenialReason());
    }

    @Test
    @DisplayName("Tenant Isolation: Unauthorized user accessing another company's usage throws AccessDeniedException")
    void testTenantIsolation_Blocked() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(501L, 101L)).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () ->
                workspaceUsageController.getWorkspaceUsage(501L, candidatePrincipal)
        );
    }

    @Test
    @DisplayName("Quota Consumption UI Contract: Consuming quota updates remaining counter and returns response")
    void testQuotaConsumption_DecrementsCounter() {
        when(userRepository.findById(201L)).thenReturn(Optional.of(companyOwnerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(501L, 201L)).thenReturn(Optional.of(
                CompanyMember.builder().id(2L).company(activeCompany).user(companyOwnerUser).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build()
        ));
        when(companyRepository.findById(501L)).thenReturn(Optional.of(activeCompany));
        when(subscriptionRepository.findByCompanyIdAndStatus(501L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());
        when(jobPostingRepository.findByCompanyId(501L)).thenReturn(Collections.emptyList());
        when(seatAllocationRepository.findByCompanyIdAndStatus(501L, SeatAllocationStatus.ALLOCATED)).thenReturn(Collections.emptyList());

        FeatureAccessEvaluationDto allowedEval = FeatureAccessEvaluationDto.builder()
                .overallAllowed(true)
                .rolePermissionGranted(true)
                .resourceAuthorizationGranted(true)
                .subscriptionEntitlementGranted(true)
                .build();
        when(matrixService.evaluateAccess(any(), eq("JOB_POSTINGS"), eq(501L), any(), any()))
                .thenReturn(allowedEval);

        ConsumeWorkspaceQuotaRequest request = ConsumeWorkspaceQuotaRequest.builder()
                .companyId(501L)
                .quantity(1L)
                .idempotencyKey("ui-test-" + System.currentTimeMillis())
                .build();

        ResponseEntity<ApiResponse<ConsumeWorkspaceQuotaResponse>> response =
                workspaceUsageController.consumeQuota("JOB_POSTINGS", request, companyOwnerPrincipal);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        ConsumeWorkspaceQuotaResponse data = response.getBody().getData();
        assertNotNull(data);
        assertTrue(data.isSuccess());
        assertEquals("JOB_POSTINGS", data.getFeatureCode());
        assertEquals(1L, data.getNewTotalUsed());
        assertEquals(4L, data.getRemaining());
    }

    @Test
    @DisplayName("Usage Limit Exceeded Exception Contract: Structured payload matches frontend modal requirements")
    void testUsageLimitExceededException_Contract() {
        UsageLimitExceededException ex = new UsageLimitExceededException(
                "JOB_POSTINGS", 5, 5, "Usage limit exceeded for feature: JOB_POSTINGS"
        );

        assertEquals("JOB_POSTINGS", ex.getFeature());
        assertEquals(5, ex.getCurrentUsage());
        assertEquals(5, ex.getConfiguredLimit());
        assertEquals(0, ex.getRemainingUsage());
        assertEquals("/app/superadmin/billing/", ex.getUpgradeUrl());
        assertTrue(ex.getMessage().contains("JOB_POSTINGS"));
    }

    @Test
    @DisplayName("Feature Not Entitled Exception Contract: Correctly identifies non-entitled feature code")
    void testFeatureNotEntitledException_Contract() {
        FeatureNotEntitledException ex = new FeatureNotEntitledException("CUSTOM_BRANDING", 501L, "Requires Pro");
        assertEquals("CUSTOM_BRANDING", ex.getFeatureCode());
        assertEquals(501L, ex.getBillingAccountId());
        assertTrue(ex.getMessage().contains("Requires Pro"));
    }
}
