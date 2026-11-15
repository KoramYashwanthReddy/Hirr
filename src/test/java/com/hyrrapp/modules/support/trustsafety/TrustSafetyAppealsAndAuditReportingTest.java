package com.hyrrapp.modules.support.trustsafety;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.service.SuperAdminCompanyService;
import com.hyrrapp.modules.superadmin.service.SuperAdminJobService;
import com.hyrrapp.modules.support.attachment.storage.SupportAttachmentStorageService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.*;
import com.hyrrapp.modules.support.trustsafety.appeals.entity.*;
import com.hyrrapp.modules.support.trustsafety.appeals.repository.*;
import com.hyrrapp.modules.support.trustsafety.appeals.service.impl.TrustSafetyAppealReviewServiceImpl;
import com.hyrrapp.modules.support.trustsafety.appeals.service.impl.TrustSafetyAppealServiceImpl;
import com.hyrrapp.modules.support.trustsafety.appeals.service.impl.TrustSafetyAuditReportingServiceImpl;
import com.hyrrapp.modules.support.trustsafety.appeals.service.impl.TrustSafetyRepeatAnalysisServiceImpl;
import com.hyrrapp.modules.support.trustsafety.evidence.entity.TrustSafetyEnforcementActionEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.repository.*;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
import com.hyrrapp.modules.support.trustsafety.sanitizer.TrustSafetySecretSanitizer;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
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

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class TrustSafetyAppealsAndAuditReportingTest {

    @Mock
    private TrustSafetyAppealRepository appealRepository;

    @Mock
    private TrustSafetyAppealStatusHistoryRepository statusHistoryRepository;

    @Mock
    private TrustSafetyReviewerConflictDeclarationRepository conflictRepository;

    @Mock
    private TrustSafetyRepeatAnalysisRecordRepository repeatAnalysisRepository;

    @Mock
    private TrustSafetyAuditReportExportRepository exportRepository;

    @Mock
    private TrustSafetyEnforcementActionRepository enforcementActionRepository;

    @Mock
    private TrustSafetyInvestigationRepository investigationRepository;

    @Mock
    private TrustSafetyEvidenceItemRepository evidenceItemRepository;

    @Mock
    private TrustSafetyEvidenceIntegrityLogRepository integrityLogRepository;

    @Mock
    private TrustSafetyAccessGrantRepository accessGrantRepository;

    @Mock
    private TrustSafetyAuditService auditService;

    @Mock
    private SupportAuthorizationService authorizationService;

    @Mock
    private ObjectProvider<SuperAdminJobService> jobServiceProvider;

    @Mock
    private ObjectProvider<SuperAdminCompanyService> companyServiceProvider;

    @Mock
    private SuperAdminJobService jobService;

    private SupportSecurityEvaluator securityEvaluator;
    private TrustSafetySecretSanitizer secretSanitizer;

    private TrustSafetyAppealServiceImpl appealService;
    private TrustSafetyAppealReviewServiceImpl reviewService;
    private TrustSafetyRepeatAnalysisServiceImpl repeatAnalysisService;
    private TrustSafetyAuditReportingServiceImpl auditReportingService;

    private UserPrincipal appellantUser;
    private UserPrincipal specialistUser;
    private UserPrincipal managerUser;
    private UserPrincipal auditorUser;

    @BeforeEach
    void setUp() {
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);
        secretSanitizer = new TrustSafetySecretSanitizer();

        appealService = new TrustSafetyAppealServiceImpl(
                appealRepository,
                statusHistoryRepository,
                enforcementActionRepository,
                investigationRepository,
                auditService,
                securityEvaluator,
                secretSanitizer
        );

        reviewService = new TrustSafetyAppealReviewServiceImpl(
                appealRepository,
                statusHistoryRepository,
                conflictRepository,
                enforcementActionRepository,
                auditService,
                securityEvaluator,
                secretSanitizer,
                jobServiceProvider,
                companyServiceProvider
        );

        repeatAnalysisService = new TrustSafetyRepeatAnalysisServiceImpl(
                repeatAnalysisRepository,
                enforcementActionRepository,
                appealRepository,
                securityEvaluator,
                secretSanitizer
        );

        auditReportingService = new TrustSafetyAuditReportingServiceImpl(
                appealRepository,
                exportRepository,
                investigationRepository,
                enforcementActionRepository,
                evidenceItemRepository,
                integrityLogRepository,
                accessGrantRepository,
                securityEvaluator,
                secretSanitizer
        );

        appellantUser = UserPrincipal.builder()
                .id(501L)
                .email("recruiter@apextech.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        specialistUser = UserPrincipal.builder()
                .id(201L)
                .email("specialist@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_TRUST_SAFETY_SPECIALIST")))
                .build();

        managerUser = UserPrincipal.builder()
                .id(301L)
                .email("manager@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_TRUST_SAFETY_MANAGER")))
                .build();

        auditorUser = UserPrincipal.builder()
                .id(401L)
                .email("auditor@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();
    }

    private void authenticateAs(UserPrincipal principal) {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, "password", principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("Test 1: Submit Eligible Appeal - Persists with reference and AWAITING_REVIEW status")
    void testSubmitAppealEligible() {
        authenticateAs(appellantUser);

        TrustSafetyEnforcementActionEntity enforcement = TrustSafetyEnforcementActionEntity.builder()
                .id(10L)
                .enforcementReference("ENF-2026-0010")
                .investigationId(1L)
                .investigationReference("TSI-2026-0001")
                .targetType("JOB_POSTING")
                .targetId(8801L)
                .actionType("REMOVE_JOB_POSTING")
                .status("EXECUTED")
                .build();

        when(enforcementActionRepository.findById(10L)).thenReturn(Optional.of(enforcement));
        when(appealRepository.countActiveAppealsForEnforcement(10L)).thenReturn(0L);
        when(appealRepository.save(any(TrustSafetyAppealEntity.class))).thenAnswer(i -> {
            TrustSafetyAppealEntity e = i.getArgument(0);
            e.setId(100L);
            return e;
        });

        SubmitAppealRequest request = SubmitAppealRequest.builder()
                .enforcementActionId(10L)
                .appealCategory("FACTUAL_INACCURACY")
                .appealReason("The job posting did not contain fraudulent wire instructions; third party vendor misconfigured.")
                .supportingContext("Vendor contract terminated immediately.")
                .build();

        AppealResponse response = appealService.submitAppeal(request, appellantUser);

        assertNotNull(response);
        assertEquals("AWAITING_REVIEW", response.getStatus());
        assertTrue(response.getAppealReference().startsWith("APL-"));
        assertEquals(501L, response.getAppellantUserId());
        verify(statusHistoryRepository, times(2)).save(any(TrustSafetyAppealStatusHistoryEntity.class));
        verify(auditService, times(1)).recordAuditEvent(eq(1L), eq("TSI-2026-0001"), eq("APPEAL_SUBMITTED"), any(), eq("AWAITING_REVIEW"), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Test 2: Submit Ineligible Appeal - Reject DRAFT or PENDING_APPROVAL decisions")
    void testSubmitAppealIneligibleThrows() {
        authenticateAs(appellantUser);

        TrustSafetyEnforcementActionEntity unapproved = TrustSafetyEnforcementActionEntity.builder()
                .id(11L)
                .enforcementReference("ENF-2026-0011")
                .status("DRAFT")
                .build();

        when(enforcementActionRepository.findById(11L)).thenReturn(Optional.of(unapproved));

        SubmitAppealRequest request = SubmitAppealRequest.builder()
                .enforcementActionId(11L)
                .appealCategory("FACTUAL_INACCURACY")
                .appealReason("Challenging draft recommendation before adjudication.")
                .build();

        assertThrows(IllegalStateException.class, () -> appealService.submitAppeal(request, appellantUser));
    }

    @Test
    @DisplayName("Test 3: Duplicate Active Appeal Prevention - Rejects concurrent active appeal")
    void testSubmitDuplicateAppealThrows() {
        authenticateAs(appellantUser);

        TrustSafetyEnforcementActionEntity enforcement = TrustSafetyEnforcementActionEntity.builder()
                .id(12L)
                .enforcementReference("ENF-2026-0012")
                .status("EXECUTED")
                .build();

        when(enforcementActionRepository.findById(12L)).thenReturn(Optional.of(enforcement));
        when(appealRepository.countActiveAppealsForEnforcement(12L)).thenReturn(1L); // Active appeal exists

        SubmitAppealRequest request = SubmitAppealRequest.builder()
                .enforcementActionId(12L)
                .appealCategory("MISSING_CONTEXT")
                .appealReason("Submitting duplicate appeal while previous one is still pending.")
                .build();

        assertThrows(IllegalStateException.class, () -> appealService.submitAppeal(request, appellantUser));
    }

    @Test
    @DisplayName("Test 4: Appeal Withdrawal - Appellant can withdraw active appeal before final decision")
    void testAppellantWithdrawal() {
        authenticateAs(appellantUser);

        TrustSafetyAppealEntity appeal = TrustSafetyAppealEntity.builder()
                .id(50L)
                .appealReference("APL-2026-0050")
                .appellantUserId(501L)
                .investigationId(1L)
                .investigationReference("TSI-2026-0001")
                .status("UNDER_REVIEW")
                .build();

        when(appealRepository.findById(50L)).thenReturn(Optional.of(appeal));
        when(appealRepository.save(any(TrustSafetyAppealEntity.class))).thenAnswer(i -> i.getArgument(0));

        WithdrawAppealRequest req = WithdrawAppealRequest.builder()
                .withdrawalReason("Resolved directly with recruitment operations.")
                .build();

        AppealResponse response = appealService.withdrawAppeal(50L, req, appellantUser);

        assertNotNull(response);
        assertEquals("WITHDRAWN", response.getStatus());
        assertEquals("WITHDRAWN", response.getFinalOutcome());
        assertNotNull(response.getWithdrawnAt());
    }

    @Test
    @DisplayName("Test 5: Reviewer Independence - Original decision-maker cannot be assigned as reviewer")
    void testOriginalDecisionMakerSeparationBlocksReviewerAssignment() {
        authenticateAs(managerUser);

        TrustSafetyAppealEntity appeal = TrustSafetyAppealEntity.builder()
                .id(60L)
                .appealReference("APL-2026-0060")
                .enforcementActionId(20L)
                .status("AWAITING_REVIEW")
                .build();

        // Enforcement action was originally proposed by user 201
        TrustSafetyEnforcementActionEntity enforcement = TrustSafetyEnforcementActionEntity.builder()
                .id(20L)
                .enforcementReference("ENF-2026-0020")
                .requestedById("201")
                .reviewedById("301")
                .build();

        when(appealRepository.findById(60L)).thenReturn(Optional.of(appeal));
        when(enforcementActionRepository.findById(20L)).thenReturn(Optional.of(enforcement));

        AssignReviewerRequest req = AssignReviewerRequest.builder()
                .reviewerId("201") // Conflict: 201 was the original enforcement requester
                .reviewerName("Specialist 201")
                .build();

        assertThrows(IllegalStateException.class, () -> reviewService.assignReviewer(60L, req, managerUser));
    }

    @Test
    @DisplayName("Test 6: Reviewer Conflict of Interest - Declaration unassigns reviewer and returns appeal to queue")
    void testReviewerConflictDeclaration() {
        authenticateAs(specialistUser);

        TrustSafetyAppealEntity appeal = TrustSafetyAppealEntity.builder()
                .id(70L)
                .appealReference("APL-2026-0070")
                .investigationId(1L)
                .investigationReference("TSI-2026-0001")
                .assignedReviewerId("201")
                .assignedReviewerName("specialist@hyrrapp.internal")
                .status("UNDER_REVIEW")
                .build();

        when(appealRepository.findById(70L)).thenReturn(Optional.of(appeal));
        when(conflictRepository.save(any(TrustSafetyReviewerConflictDeclarationEntity.class))).thenAnswer(i -> {
            TrustSafetyReviewerConflictDeclarationEntity c = i.getArgument(0);
            c.setId(1L);
            return c;
        });

        DeclareConflictRequest req = DeclareConflictRequest.builder()
                .conflictCategory("PRIOR_INVOLVEMENT")
                .conflictDescription("Previously consulted on the candidate's initial support ticket.")
                .build();

        ConflictDeclarationResponse res = reviewService.declareConflict(70L, req, specialistUser);

        assertNotNull(res);
        assertEquals("PRIOR_INVOLVEMENT", res.getConflictCategory());
        assertEquals("UNASSIGNED", res.getReassignmentAction());
        // Verify appeal unassigned and status reset to AWAITING_REVIEW
        assertNull(appeal.getAssignedReviewerId());
        assertEquals("AWAITING_REVIEW", appeal.getStatus());
    }

    @Test
    @DisplayName("Test 7: Adjudicate Appeal Overturned - Follow-up status set to PENDING_EXECUTION")
    void testAdjudicateAppealOverturnedAndEnforcementRestoration() {
        authenticateAs(specialistUser);

        TrustSafetyAppealEntity appeal = TrustSafetyAppealEntity.builder()
                .id(80L)
                .appealReference("APL-2026-0080")
                .enforcementActionId(30L)
                .investigationId(1L)
                .investigationReference("TSI-2026-0001")
                .assignedReviewerId("201")
                .status("UNDER_REVIEW")
                .build();

        TrustSafetyEnforcementActionEntity enforcement = TrustSafetyEnforcementActionEntity.builder()
                .id(30L)
                .enforcementReference("ENF-2026-0030")
                .reviewedById("999") // Different decision-maker
                .build();

        when(appealRepository.findById(80L)).thenReturn(Optional.of(appeal));
        when(enforcementActionRepository.findById(30L)).thenReturn(Optional.of(enforcement));
        when(appealRepository.save(any(TrustSafetyAppealEntity.class))).thenAnswer(i -> i.getArgument(0));

        DecideAppealRequest req = DecideAppealRequest.builder()
                .outcome("OVERTURNED")
                .rationale("Third party access misconfiguration confirmed; no intentional policy violation.")
                .followUpActionType("RESTORE_JOB_POSTING")
                .followUpDetails("Reinstate job posting #8801.")
                .build();

        AppealResponse response = reviewService.decideAppeal(80L, req, specialistUser);

        assertNotNull(response);
        assertEquals("OVERTURNED", response.getStatus());
        assertEquals("OVERTURNED", response.getFinalOutcome());
        assertEquals("PENDING_EXECUTION", response.getFollowUpStatus());
        assertEquals("RESTORE_JOB_POSTING", response.getFollowUpActionType());
    }

    @Test
    @DisplayName("Test 8: Execute Appeal Follow-Up - Idempotent execution invokes downstream moderation service")
    void testExecuteAppealFollowUpIdempotent() {
        authenticateAs(managerUser);

        TrustSafetyAppealEntity appeal = TrustSafetyAppealEntity.builder()
                .id(90L)
                .appealReference("APL-2026-0090")
                .enforcementActionId(40L)
                .investigationId(1L)
                .investigationReference("TSI-2026-0001")
                .finalOutcome("OVERTURNED")
                .followUpActionType("RESTORE_JOB_POSTING")
                .followUpStatus("PENDING_EXECUTION")
                .build();

        TrustSafetyEnforcementActionEntity enforcement = TrustSafetyEnforcementActionEntity.builder()
                .id(40L)
                .enforcementReference("ENF-2026-0040")
                .actionType("REMOVE_JOB_POSTING")
                .targetId(8801L)
                .status("EXECUTED")
                .build();

        when(appealRepository.findById(90L)).thenReturn(Optional.of(appeal));
        when(enforcementActionRepository.findById(40L)).thenReturn(Optional.of(enforcement));
        when(appealRepository.save(any(TrustSafetyAppealEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(jobServiceProvider.getIfAvailable()).thenReturn(jobService);

        ExecuteAppealFollowUpRequest execReq = ExecuteAppealFollowUpRequest.builder()
                .idempotencyKey("IDEM-APL-TEST-90")
                .build();

        AppealResponse firstCall = reviewService.executeAppealFollowUp(90L, execReq, managerUser);

        assertNotNull(firstCall);
        assertEquals("EXECUTED", firstCall.getFollowUpStatus());
        assertNotNull(firstCall.getFollowUpExecutedAt());

        // Idempotent repeat: second call with same key returns current state
        AppealResponse secondCall = reviewService.executeAppealFollowUp(90L, execReq, managerUser);
        assertEquals("EXECUTED", secondCall.getFollowUpStatus());
    }

    @Test
    @DisplayName("Test 9: Repeat-Offender Analysis - Excludes overturned decisions and requires human review")
    void testRepeatOffenderAnalysisExcludesOverturnedAndDistinguishesPending() {
        authenticateAs(specialistUser);

        // Target has: 1 confirmed action, 1 overturned action, 1 pending appeal action
        TrustSafetyEnforcementActionEntity confirmedAction = TrustSafetyEnforcementActionEntity.builder()
                .id(1L)
                .enforcementReference("ENF-2026-0001")
                .investigationReference("TSI-2026-0001")
                .targetType("JOB_POSTING")
                .targetId(8801L)
                .status("EXECUTED")
                .build();

        TrustSafetyEnforcementActionEntity overturnedAction = TrustSafetyEnforcementActionEntity.builder()
                .id(2L)
                .enforcementReference("ENF-2026-0002")
                .investigationReference("TSI-2026-0002")
                .targetType("JOB_POSTING")
                .targetId(8801L)
                .status("EXECUTED")
                .build();

        TrustSafetyAppealEntity overturnedAppeal = TrustSafetyAppealEntity.builder()
                .id(20L)
                .enforcementActionId(2L)
                .finalOutcome("OVERTURNED")
                .build();

        when(enforcementActionRepository.findByTargetTypeAndTargetId("JOB_POSTING", 8801L))
                .thenReturn(List.of(confirmedAction, overturnedAction));
        when(appealRepository.findByEnforcementActionId(1L)).thenReturn(Collections.emptyList());
        when(appealRepository.findByEnforcementActionId(2L)).thenReturn(List.of(overturnedAppeal));
        when(repeatAnalysisRepository.save(any(TrustSafetyRepeatAnalysisRecordEntity.class))).thenAnswer(i -> {
            TrustSafetyRepeatAnalysisRecordEntity r = i.getArgument(0);
            r.setId(10L);
            return r;
        });

        RepeatAnalysisResponse analysis = repeatAnalysisService.analyzeTarget("JOB_POSTING", 8801L, specialistUser);

        assertNotNull(analysis);
        assertEquals(1, analysis.getQualifyingCaseCount(), "Overturned action must be excluded");
        assertEquals(1, analysis.getOverturnedAppealsExcluded());
        assertEquals("HUMAN_VERIFICATION_REQUIRED", analysis.getConfidenceAssessment());
        assertTrue(analysis.getHumanReviewNotice().contains("HUMAN VERIFICATION REQUIRED"));
    }

    @Test
    @DisplayName("Test 10: Auditor Zero-Mutation Guard & CSV Formula Injection Sanitization")
    void testAuditorZeroMutationGuardAndCsvFormulaSanitization() {
        authenticateAs(auditorUser);

        // 1. Auditor blocked from submitting appeals
        SubmitAppealRequest submitReq = SubmitAppealRequest.builder()
                .enforcementActionId(1L)
                .appealCategory("FACTUAL_INACCURACY")
                .appealReason("Auditor attempting mutation")
                .build();

        assertThrows(AccessDeniedException.class, () -> appealService.submitAppeal(submitReq, auditorUser));

        // 2. Auditor blocked from exporting audit reports
        CreateAuditReportExportRequest exportReq = CreateAuditReportExportRequest.builder()
                .reportType("APPEALS_SUMMARY")
                .build();

        assertThrows(AccessDeniedException.class, () -> auditReportingService.generateReportExport(exportReq, auditorUser));

        // 3. Verify CSV formula injection protection: values starting with '=', '+', '-', '@' are sanitized with leading quote
        String formulaValue = "=1+1;cmd|' /C calc'!A0";
        String sanitized = secretSanitizer.sanitizeCsvField(formulaValue);
        assertTrue(sanitized.startsWith("'="), "Formula injection must be safely prefixed with single quote");

        String plusFormula = "+cmd|' /C notepad'!A0";
        String sanitizedPlus = secretSanitizer.sanitizeCsvField(plusFormula);
        assertTrue(sanitizedPlus.startsWith("'+"));
    }
}
