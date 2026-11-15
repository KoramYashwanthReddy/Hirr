package com.hyrrapp.modules.support.trustsafety;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminCompanyService;
import com.hyrrapp.modules.superadmin.service.SuperAdminJobService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.trustsafety.dto.RegisterInvestigationRequest;
import com.hyrrapp.modules.support.trustsafety.dto.TrustSafetyInvestigationResponse;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
import com.hyrrapp.modules.support.trustsafety.sanitizer.TrustSafetySecretSanitizer;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.*;
import com.hyrrapp.modules.support.trustsafety.recruitment.entity.*;
import com.hyrrapp.modules.support.trustsafety.recruitment.repository.*;
import com.hyrrapp.modules.support.trustsafety.recruitment.service.impl.*;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyInvestigationService;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class RecruitmentIntegrityInvestigationTest {

    @Mock
    private RecruitmentInvestigationRepository recruitmentInvestigationRepository;

    @Mock
    private TrustSafetyInvestigationRepository trustSafetyInvestigationRepository;

    @Mock
    private RecruitmentAllegationRepository allegationRepository;

    @Mock
    private TrustSafetyRiskIndicatorRepository riskIndicatorRepository;

    @Mock
    private ProtectiveActionRecommendationRepository recommendationRepository;

    @Mock
    private RelatedInvestigationLinkRepository relatedLinkRepository;

    @Mock
    private TrustSafetyInvestigationService trustSafetyInvestigationService;

    @Mock
    private TrustSafetyAuditService auditService;

    @Mock
    private TrustSafetyNotificationService notificationService;

    @Mock
    private SupportAuthorizationService authorizationService;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ObjectProvider<SuperAdminJobService> jobServiceProvider;

    @Mock
    private ObjectProvider<SuperAdminCompanyService> companyServiceProvider;

    @Mock
    private SuperAdminJobService superAdminJobService;

    @Mock
    private SuperAdminCompanyService superAdminCompanyService;

    private TrustSafetySecretSanitizer sanitizer;
    private SupportSecurityEvaluator securityEvaluator;
    private RecruitmentAllegationServiceImpl allegationService;
    private RiskIndicatorServiceImpl riskIndicatorService;
    private ProtectiveActionServiceImpl protectiveActionService;
    private RecruitmentIntegrityInvestigationServiceImpl recruitmentInvestigationService;

    private UserPrincipal specialistUser;
    private UserPrincipal managerUser;
    private UserPrincipal auditorUser;
    private UserPrincipal companyOwnerUser;
    private UserPrincipal generalSupportUser;

    @BeforeEach
    void setUp() {
        sanitizer = new TrustSafetySecretSanitizer();
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        riskIndicatorService = new RiskIndicatorServiceImpl(
                riskIndicatorRepository,
                trustSafetyInvestigationRepository,
                auditService,
                securityEvaluator
        );

        allegationService = new RecruitmentAllegationServiceImpl(
                allegationRepository,
                trustSafetyInvestigationRepository,
                auditService,
                sanitizer,
                securityEvaluator,
                riskIndicatorService
        );

        protectiveActionService = new ProtectiveActionServiceImpl(
                recommendationRepository,
                trustSafetyInvestigationRepository,
                auditService,
                securityEvaluator,
                jobServiceProvider,
                companyServiceProvider
        );

        recruitmentInvestigationService = new RecruitmentIntegrityInvestigationServiceImpl(
                recruitmentInvestigationRepository,
                allegationRepository,
                riskIndicatorRepository,
                recommendationRepository,
                relatedLinkRepository,
                trustSafetyInvestigationRepository,
                trustSafetyInvestigationService,
                allegationService,
                riskIndicatorService,
                auditService,
                sanitizer,
                securityEvaluator,
                jobPostingRepository,
                companyRepository,
                userRepository
        );

        specialistUser = UserPrincipal.builder()
                .id(201L)
                .email("spec@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_TRUST_SAFETY_SPECIALIST")))
                .build();

        managerUser = UserPrincipal.builder()
                .id(202L)
                .email("mgr@hyrrapp.internal")
                .authorities(List.of(
                        new SimpleGrantedAuthority("ROLE_TRUST_SAFETY_MANAGER"),
                        new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")
                ))
                .build();

        auditorUser = UserPrincipal.builder()
                .id(203L)
                .email("auditor@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        companyOwnerUser = UserPrincipal.builder()
                .id(204L)
                .email("owner@external-company.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();

        generalSupportUser = UserPrincipal.builder()
                .id(205L)
                .email("agent@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();
    }

    private void authenticateAs(UserPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
    }

    @Test
    @DisplayName("1. Create recruitment integrity investigation with job and company context snapshots")
    void testCreateRecruitmentInvestigationSuccess() {
        authenticateAs(specialistUser);

        CreateRecruitmentInvestigationRequest req = CreateRecruitmentInvestigationRequest.builder()
                .title("Investigation into fraudulent Senior Java Engineer role")
                .initialSummary("Candidate reports fake job posting requesting payment.")
                .severity("HIGH")
                .priority("HIGH")
                .confidentialityLevel("HIGHLY_RESTRICTED")
                .investigationSubType("FRAUDULENT_JOB")
                .targetJobId(101L)
                .targetCompanyId(202L)
                .build();

        TrustSafetyInvestigationResponse baseResponse = TrustSafetyInvestigationResponse.builder()
                .id(1L)
                .investigationReference("TSI-2026-0101")
                .title(req.getTitle())
                .status("OPEN")
                .severity(req.getSeverity())
                .priority(req.getPriority())
                .confidentialityLevel(req.getConfidentialityLevel())
                .category("RECRUITMENT_INTEGRITY")
                .initialSummary(req.getInitialSummary())
                .assignedInvestigatorId(String.valueOf(specialistUser.getId()))
                .assignedInvestigatorName(specialistUser.getUsername())
                .dueDate(LocalDateTime.now().plusDays(3))
                .hasConflictOfInterest(false)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(trustSafetyInvestigationService.registerInvestigation(any(RegisterInvestigationRequest.class), eq(specialistUser)))
                .thenReturn(baseResponse);

        TrustSafetyInvestigationEntity baseInv = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0101")
                .confidentialityLevel("HIGHLY_RESTRICTED")
                .build();
        when(trustSafetyInvestigationRepository.findById(1L)).thenReturn(Optional.of(baseInv));

        JobPosting job = new JobPosting();
        job.setId(101L);
        job.setTitle("Senior Java Engineer");
        job.setStatus("ACTIVE");
        job.setCompany("Apex Global Tech");
        job.setLocation("Remote");
        when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(job));

        Company company = new Company();
        company.setId(202L);
        company.setName("Apex Global Tech");
        company.setStatus("VERIFIED");
        company.setWebsite("https://apexglobal.internal");
        when(companyRepository.findById(202L)).thenReturn(Optional.of(company));

        RecruitmentInvestigationEntity savedEntity = RecruitmentInvestigationEntity.builder()
                .id(1L)
                .investigationId(1L)
                .investigationReference("TSI-2026-0101")
                .investigationSubType("FRAUDULENT_JOB")
                .targetJobId(101L)
                .targetCompanyId(202L)
                .jobSnapshotTitle("Senior Java Engineer")
                .jobSnapshotCompanyName("Apex Global Tech")
                .finalFinding("INCONCLUSIVE")
                .findingRationale("Initial registration awaiting evidence.")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(recruitmentInvestigationRepository.save(any(RecruitmentInvestigationEntity.class)))
                .thenReturn(savedEntity);

        when(riskIndicatorRepository.save(any(TrustSafetyRiskIndicatorEntity.class)))
                .thenAnswer(invocation -> {
                    TrustSafetyRiskIndicatorEntity ind = invocation.getArgument(0);
                    ind.setId(56L);
                    return ind;
                });

        RecruitmentInvestigationResponse response = recruitmentInvestigationService.createRecruitmentInvestigation(req, specialistUser);

        assertNotNull(response);
        assertEquals("TSI-2026-0101", response.getInvestigationReference());
        assertEquals("FRAUDULENT_JOB", response.getInvestigationSubType());
        assertEquals(101L, response.getTargetJobId());
        assertEquals("Senior Java Engineer", response.getJobSnapshotTitle());
        assertEquals(202L, response.getTargetCompanyId());
        assertEquals("Apex Global Tech", response.getJobSnapshotCompanyName());

        verify(trustSafetyInvestigationService, times(1)).registerInvestigation(any(), eq(specialistUser));
        verify(recruitmentInvestigationRepository, times(1)).save(any(RecruitmentInvestigationEntity.class));
    }

    @Test
    @DisplayName("2. Record allegation with payment details preserves UNVERIFIED status")
    void testRecordAllegationWithPaymentDetails() {
        authenticateAs(specialistUser);

        TrustSafetyInvestigationEntity baseInv = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0101")
                .confidentialityLevel("HIGHLY_RESTRICTED")
                .build();
        when(trustSafetyInvestigationRepository.findById(1L)).thenReturn(Optional.of(baseInv));

        RecordAllegationRequest req = RecordAllegationRequest.builder()
                .allegationCategory("APPLICANT_PAYMENT_REQUEST")
                .description("Recruiter demanded $250 background verification check fee.")
                .isPaymentRequested(true)
                .reportedPaymentAmount(new BigDecimal("250.00"))
                .reportedPaymentCurrency("USD")
                .reportedPaymentPurpose("Background Verification Fee")
                .build();

        when(allegationRepository.save(any(RecruitmentAllegationEntity.class)))
                .thenAnswer(invocation -> {
                    RecruitmentAllegationEntity entity = invocation.getArgument(0);
                    entity.setId(10L);
                    entity.setCreatedAt(LocalDateTime.now());
                    entity.setUpdatedAt(LocalDateTime.now());
                    return entity;
                });

        RecruitmentAllegationResponse response = allegationService.recordAllegation(1L, req, specialistUser);

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertEquals("APPLICANT_PAYMENT_REQUEST", response.getAllegationCategory());
        assertEquals("UNVERIFIED", response.getAllegationStatus(), "Allegation must start as UNVERIFIED (honest system invariant)");
        assertTrue(response.getIsPaymentRequested());
        assertEquals(new BigDecimal("250.00"), response.getReportedPaymentAmount());
    }

    @Test
    @DisplayName("3. Recording payment request allegation triggers automatic PAYMENT_REQUEST_ALLEGED risk indicator")
    void testPaymentRequestAutomaticallyTriggersRiskIndicator() {
        authenticateAs(specialistUser);

        TrustSafetyInvestigationEntity baseInv = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0101")
                .confidentialityLevel("HIGHLY_RESTRICTED")
                .build();
        when(trustSafetyInvestigationRepository.findById(1L)).thenReturn(Optional.of(baseInv));

        RecordAllegationRequest req = RecordAllegationRequest.builder()
                .allegationCategory("ADVANCE_FEE_SCAM")
                .description("Recruiter asked $500 security deposit for laptop.")
                .isPaymentRequested(true)
                .reportedPaymentAmount(new BigDecimal("500.00"))
                .reportedPaymentCurrency("USD")
                .reportedPaymentPurpose("Laptop Security Deposit")
                .build();

        when(allegationRepository.save(any(RecruitmentAllegationEntity.class)))
                .thenAnswer(invocation -> {
                    RecruitmentAllegationEntity entity = invocation.getArgument(0);
                    entity.setId(11L);
                    entity.setCreatedAt(LocalDateTime.now());
                    entity.setUpdatedAt(LocalDateTime.now());
                    return entity;
                });

        when(riskIndicatorRepository.save(any(TrustSafetyRiskIndicatorEntity.class)))
                .thenAnswer(invocation -> {
                    TrustSafetyRiskIndicatorEntity ind = invocation.getArgument(0);
                    ind.setId(55L);
                    return ind;
                });

        allegationService.recordAllegation(1L, req, specialistUser);

        // Verify riskIndicatorRepository.save was called with PAYMENT_REQUEST_ALLEGED
        verify(riskIndicatorRepository, atLeastOnce()).save(argThat(ind ->
                "PAYMENT_REQUEST_ALLEGED".equals(ind.getIndicatorType()) &&
                "ACTIVE".equals(ind.getReviewStatus())
        ));
    }

    @Test
    @DisplayName("4. Risk indicator review and dismissal lifecycle")
    void testRiskIndicatorReviewAndDismissal() {
        authenticateAs(specialistUser);

        TrustSafetyRiskIndicatorEntity indicator = TrustSafetyRiskIndicatorEntity.builder()
                .id(50L)
                .investigationId(1L)
                .investigationReference("TSI-2026-0101")
                .indicatorType("PAYMENT_REQUEST_ALLEGED")
                .indicatorDescription("Alleged Payment Request")
                .plainLanguageExplanation("An applicant allegation reported an explicit request for money.")
                .reviewStatus("ACTIVE")
                .createdAt(LocalDateTime.now())
                .build();

        when(riskIndicatorRepository.findById(50L)).thenReturn(Optional.of(indicator));
        when(riskIndicatorRepository.save(any(TrustSafetyRiskIndicatorEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReviewRiskIndicatorRequest req = ReviewRiskIndicatorRequest.builder()
                .reviewStatus("DISMISSED")
                .reviewerAssessment("Disproven: Chat screenshots showed applicant fabricated fee request.")
                .dismissalReason("Fabricated report confirmed upon candidate interview")
                .build();

        RiskIndicatorResponse response = riskIndicatorService.reviewRiskIndicator(1L, 50L, req, specialistUser);

        assertNotNull(response);
        assertEquals("DISMISSED", response.getReviewStatus());
        assertEquals("Disproven: Chat screenshots showed applicant fabricated fee request.", response.getReviewerAssessment());
        assertEquals("Fabricated report confirmed upon candidate interview", response.getDismissalReason());
        assertEquals(String.valueOf(specialistUser.getId()), response.getReviewedById());
        assertNotNull(response.getReviewedAt());
    }

    @Test
    @DisplayName("5. Create and submit protective recommendation for review")
    void testCreateAndSubmitProtectiveRecommendation() {
        authenticateAs(specialistUser);

        TrustSafetyInvestigationEntity baseInv = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0101")
                .confidentialityLevel("HIGHLY_RESTRICTED")
                .build();
        when(trustSafetyInvestigationRepository.findById(1L)).thenReturn(Optional.of(baseInv));

        CreateRecommendationRequest req = CreateRecommendationRequest.builder()
                .recommendationType("RESTRICT_JOB_POSTING")
                .targetEntityType("JOB_POSTING")
                .targetEntityId("101")
                .rationale("Multiple candidates reported cryptocurrency payment demands.")
                .build();

        when(recommendationRepository.save(any(ProtectiveActionRecommendationEntity.class)))
                .thenAnswer(invocation -> {
                    ProtectiveActionRecommendationEntity entity = invocation.getArgument(0);
                    entity.setId(100L);
                    entity.setCreatedAt(LocalDateTime.now());
                    entity.setUpdatedAt(LocalDateTime.now());
                    return entity;
                });

        RecommendationResponse created = protectiveActionService.createRecommendation(1L, req, specialistUser);
        assertNotNull(created);
        assertEquals(100L, created.getId());
        assertEquals("DRAFT", created.getStatus());

        // Submit for review
        ProtectiveActionRecommendationEntity pendingEntity = ProtectiveActionRecommendationEntity.builder()
                .id(100L)
                .investigationId(1L)
                .investigationReference("TSI-2026-0101")
                .recommendationType("RESTRICT_JOB_POSTING")
                .targetEntityType("JOB_POSTING")
                .targetEntityId("101")
                .requestedById(String.valueOf(specialistUser.getId()))
                .status("DRAFT")
                .build();
        when(recommendationRepository.findById(100L)).thenReturn(Optional.of(pendingEntity));

        RecommendationResponse submitted = protectiveActionService.submitRecommendationForReview(1L, 100L, specialistUser);
        assertNotNull(submitted);
        assertEquals("SUBMITTED_FOR_REVIEW", submitted.getStatus());
    }

    @Test
    @DisplayName("6. Recommendation review enforces Separation of Duties (requester cannot self-approve)")
    void testRecommendationReviewSeparationOfDutiesEnforcement() {
        authenticateAs(specialistUser);

        ProtectiveActionRecommendationEntity rec = ProtectiveActionRecommendationEntity.builder()
                .id(101L)
                .investigationId(1L)
                .investigationReference("TSI-2026-0101")
                .recommendationType("RESTRICT_JOB_POSTING")
                .targetEntityType("JOB_POSTING")
                .targetEntityId("101")
                .requestedById(String.valueOf(specialistUser.getId())) // Requester is specialistUser
                .status("SUBMITTED_FOR_REVIEW")
                .build();

        when(recommendationRepository.findById(101L)).thenReturn(Optional.of(rec));

        ReviewRecommendationRequest reviewReq = ReviewRecommendationRequest.builder()
                .decision("APPROVED")
                .reviewDecisionNotes("Self-approval attempt.")
                .build();

        // 1. Requester attempting self-approval -> must throw AccessDeniedException
        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                protectiveActionService.reviewRecommendation(1L, 101L, reviewReq, specialistUser)
        );
        assertTrue(ex.getMessage().contains("Separation of duties violation"));

        // 2. Manager reviewing recommendation -> succeeds
        authenticateAs(managerUser);
        when(recommendationRepository.save(any(ProtectiveActionRecommendationEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReviewRecommendationRequest validReviewReq = ReviewRecommendationRequest.builder()
                .decision("APPROVED")
                .reviewDecisionNotes("Approved after cross-checking payment proof.")
                .build();

        RecommendationResponse approved = protectiveActionService.reviewRecommendation(1L, 101L, validReviewReq, managerUser);
        assertEquals("APPROVED", approved.getStatus());
        assertEquals(String.valueOf(managerUser.getId()), approved.getReviewedById());
        assertNotNull(approved.getReviewedAt());
    }

    @Test
    @DisplayName("7. Execute approved recommendation invokes SuperAdmin moderation service")
    void testExecuteApprovedRecommendationInvokesModeration() {
        authenticateAs(managerUser);

        ProtectiveActionRecommendationEntity rec = ProtectiveActionRecommendationEntity.builder()
                .id(102L)
                .investigationId(1L)
                .investigationReference("TSI-2026-0101")
                .recommendationType("RESTRICT_JOB_POSTING")
                .targetEntityType("JOB_POSTING")
                .targetEntityId("101")
                .status("APPROVED")
                .requestedById("201")
                .reviewedById("202")
                .build();

        when(recommendationRepository.findById(102L)).thenReturn(Optional.of(rec));
        when(jobServiceProvider.getIfAvailable()).thenReturn(superAdminJobService);
        when(recommendationRepository.save(any(ProtectiveActionRecommendationEntity.class))).thenAnswer(i -> i.getArgument(0));

        ExecuteRecommendationRequest execReq = ExecuteRecommendationRequest.builder()
                .executionNotes("Job suspended via SuperAdminJobService.")
                .build();

        RecommendationResponse response = protectiveActionService.executeRecommendation(1L, 102L, execReq, managerUser);

        assertEquals("EXECUTED", response.getStatus());
        assertEquals(String.valueOf(managerUser.getId()), response.getExecutionActorId());
        assertNotNull(response.getExecutionTimestamp());

        // Verify SuperAdminJobService.updateJobStatus was called to suspend the job
        verify(superAdminJobService, times(1)).updateJobStatus(eq(101L), eq("SUSPENDED"), any());
    }

    @Test
    @DisplayName("8. Record structured investigation finding with rationale")
    void testRecordInvestigationFinding() {
        authenticateAs(specialistUser);

        RecruitmentInvestigationEntity inv = RecruitmentInvestigationEntity.builder()
                .id(1L)
                .investigationId(1L)
                .investigationReference("TSI-2026-0101")
                .finalFinding("INCONCLUSIVE")
                .build();

        when(recruitmentInvestigationRepository.findById(1L)).thenReturn(Optional.of(inv));
        when(recruitmentInvestigationRepository.save(any(RecruitmentInvestigationEntity.class))).thenAnswer(i -> i.getArgument(0));

        RecordInvestigationFindingRequest req = RecordInvestigationFindingRequest.builder()
                .finalFinding("VIOLATION_SUBSTANTIATED")
                .findingRationale("Extensive evidence confirms recruiter requested applicant advance fees and used spoofed domain.")
                .followUpNotes("Flagged company domain for external abuse report.")
                .build();

        RecruitmentInvestigationResponse response = recruitmentInvestigationService.recordInvestigationFinding(1L, req, specialistUser);

        assertEquals("VIOLATION_SUBSTANTIATED", response.getFinalFinding());
        assertEquals("Extensive evidence confirms recruiter requested applicant advance fees and used spoofed domain.", response.getFindingRationale());
        assertEquals("Flagged company domain for external abuse report.", response.getFollowUpNotes());
    }

    @Test
    @DisplayName("9. Auditor Zero-Mutation Guard blocks auditor role from mutation actions")
    void testAuditorZeroMutationGuardOnRecruitmentActions() {
        authenticateAs(auditorUser);

        // canViewRecruitmentDashboard should be allowed for auditor
        assertTrue(securityEvaluator.canViewRecruitmentDashboard());

        // Auditor must NOT have mutation authorities
        assertFalse(securityEvaluator.canCreateRecruitmentInvestigation(), "Auditor cannot create recruitment investigations");
        assertFalse(securityEvaluator.canManageAllegations(), "Auditor cannot manage allegations");
        assertFalse(securityEvaluator.canReviewRiskIndicators(), "Auditor cannot review risk indicators");
        assertFalse(securityEvaluator.canCreateProtectiveRecommendation(), "Auditor cannot create recommendations");
        assertFalse(securityEvaluator.canExecuteProtectiveAction(), "Auditor cannot execute protective actions");
        assertFalse(securityEvaluator.canRecordRecruitmentFinding(), "Auditor cannot record findings");
    }

    @Test
    @DisplayName("10. Company owners and general support are completely isolated from recruitment investigations")
    void testCompanyOwnerAndGeneralSupportIsolation() {
        // Company owner isolation
        authenticateAs(companyOwnerUser);
        assertFalse(securityEvaluator.canViewRecruitmentDashboard(), "Company owner must not access recruitment dashboard");
        assertFalse(securityEvaluator.canCreateRecruitmentInvestigation(), "Company owner must not create recruitment investigations");

        // General support isolation
        authenticateAs(generalSupportUser);
        assertFalse(securityEvaluator.canViewRecruitmentDashboard(), "General support agent must not access confidential recruitment dashboard");
        assertFalse(securityEvaluator.canCreateRecruitmentInvestigation(), "General support agent must not create confidential recruitment investigations");
    }
}
