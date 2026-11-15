package com.hyrrapp.modules.support.trustsafety;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.service.SuperAdminCompanyService;
import com.hyrrapp.modules.superadmin.service.SuperAdminJobService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.*;
import com.hyrrapp.modules.support.trustsafety.misconduct.entity.*;
import com.hyrrapp.modules.support.trustsafety.misconduct.repository.*;
import com.hyrrapp.modules.support.trustsafety.misconduct.service.impl.MisconductRecommendationServiceImpl;
import com.hyrrapp.modules.support.trustsafety.misconduct.service.impl.MisconductReportServiceImpl;
import com.hyrrapp.modules.support.trustsafety.misconduct.service.impl.MisconductTriageServiceImpl;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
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
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class MisconductReportingInvestigationTest {

    @Mock
    private TrustSafetyMisconductReportRepository reportRepository;

    @Mock
    private TrustSafetyReportInfoRequestRepository infoRequestRepository;

    @Mock
    private TrustSafetyReportTriageDecisionRepository triageDecisionRepository;

    @Mock
    private TrustSafetyMisconductRecommendationRepository recommendationRepository;

    @Mock
    private TrustSafetyReportNoteRepository noteRepository;

    @Mock
    private TrustSafetyInvestigationRepository investigationRepository;

    @Mock
    private TrustSafetyAuditService auditService;

    @Mock
    private SupportAuthorizationService authorizationService;

    @Mock
    private ObjectProvider<SuperAdminJobService> jobServiceProvider;

    @Mock
    private ObjectProvider<SuperAdminCompanyService> companyServiceProvider;

    private SupportSecurityEvaluator securityEvaluator;
    private MisconductReportServiceImpl reportService;
    private MisconductTriageServiceImpl triageService;
    private MisconductRecommendationServiceImpl recommendationService;

    private UserPrincipal candidateUser;
    private UserPrincipal specialistUser;
    private UserPrincipal managerUser;
    private UserPrincipal auditorUser;
    private UserPrincipal companyOwnerUser;

    @BeforeEach
    void setUp() {
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        reportService = new MisconductReportServiceImpl(
                reportRepository,
                infoRequestRepository,
                auditService,
                securityEvaluator
        );

        triageService = new MisconductTriageServiceImpl(
                reportRepository,
                triageDecisionRepository,
                infoRequestRepository,
                recommendationRepository,
                noteRepository,
                investigationRepository,
                auditService,
                securityEvaluator
        );

        recommendationService = new MisconductRecommendationServiceImpl(
                recommendationRepository,
                reportRepository,
                auditService,
                securityEvaluator,
                jobServiceProvider,
                companyServiceProvider
        );

        candidateUser = UserPrincipal.builder()
                .id(101L)
                .email("candidate@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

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
                .email("owner@company.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();
    }

    private void authenticateAs(UserPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
    }

    @Test
    @DisplayName("Test 1: Submit Misconduct Report Success - Authenticated User")
    void testSubmitMisconductReportSuccess() {
        authenticateAs(candidateUser);

        SubmitMisconductReportRequest request = SubmitMisconductReportRequest.builder()
                .reportType("HARASSMENT")
                .reportCategory("HARASSING_RECRUITMENT_COMMUNICATION")
                .targetType("RECRUITER")
                .targetId(501L)
                .targetName("Unprofessional Recruiter")
                .description("Recruiter sent repeated late-night unsolicited messages demanding immediate responses.")
                .goodFaithConfirmed(true)
                .build();

        when(reportRepository.findPotentialDuplicates(any(), any(), any(), any(), any()))
                .thenReturn(Collections.emptyList());

        when(reportRepository.save(any(TrustSafetyMisconductReportEntity.class))).thenAnswer(invocation -> {
            TrustSafetyMisconductReportEntity saved = invocation.getArgument(0);
            saved.setId(10L);
            saved.setCreatedAt(LocalDateTime.now());
            saved.setUpdatedAt(LocalDateTime.now());
            return saved;
        });

        UserVisibleReportResponse response = reportService.submitReport(request, candidateUser);

        assertNotNull(response);
        assertNotNull(response.getReportReference());
        assertTrue(response.getReportReference().startsWith("MCR-"));
        assertEquals("HARASSMENT", response.getReportType());
        assertEquals("RECEIVED", response.getUserVisibleStatus());

        verify(reportRepository, times(1)).save(any(TrustSafetyMisconductReportEntity.class));
        verify(auditService, times(1)).recordAuditEvent(any(), eq(response.getReportReference()), eq("MISCONDUCT_REPORT_SUBMITTED"), any(), eq("SUBMITTED"), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Test 2: Credible Threat Analysis Sets URGENT Priority Without Auto-Punishing Target")
    void testSubmitMisconductReportCredibleThreatUrgency() {
        authenticateAs(candidateUser);

        SubmitMisconductReportRequest request = SubmitMisconductReportRequest.builder()
                .reportType("ABUSE")
                .reportCategory("THREATENING_COMMUNICATIONS")
                .targetType("USER")
                .targetId(502L)
                .targetName("Hostile User")
                .description("The individual made credible threats of physical violence and stalking after an interview.")
                .goodFaithConfirmed(true)
                .build();

        when(reportRepository.findPotentialDuplicates(any(), any(), any(), any(), any()))
                .thenReturn(Collections.emptyList());

        when(reportRepository.save(any(TrustSafetyMisconductReportEntity.class))).thenAnswer(invocation -> {
            TrustSafetyMisconductReportEntity saved = invocation.getArgument(0);
            saved.setId(11L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });

        UserVisibleReportResponse response = reportService.submitReport(request, candidateUser);

        assertNotNull(response);
        // Verify entity was saved with URGENT priority and CREDIBLE_THREAT_ALLEGED indicator
        verify(reportRepository).save(argThat(entity ->
                "URGENT".equals(entity.getPriority()) &&
                "CREDIBLE_THREAT_ALLEGED".equals(entity.getUrgencyIndicator()) &&
                Boolean.TRUE.equals(entity.getRequiresConfidentialityHandling()) &&
                // Status remains SUBMITTED (Honest System Invariant: allegation signal only, target not automatically suspended)
                "SUBMITTED".equals(entity.getStatus())
        ));
    }

    @Test
    @DisplayName("Test 3: Sensitive Info Solicitation Flags SENSITIVE_INFO_HARVESTING")
    void testSubmitMisconductReportSensitiveInfoHarvesting() {
        authenticateAs(candidateUser);

        SubmitMisconductReportRequest request = SubmitMisconductReportRequest.builder()
                .reportType("MISCONDUCT")
                .reportCategory("INAPPROPRIATE_INFO_REQUEST")
                .targetType("JOB_POSTING")
                .targetId(8801L)
                .targetName("Data Entry Role")
                .description("Employer asked for full passport details, bank account numbers, and SSN before any interview.")
                .goodFaithConfirmed(true)
                .build();

        when(reportRepository.findPotentialDuplicates(any(), any(), any(), any(), any()))
                .thenReturn(Collections.emptyList());

        when(reportRepository.save(any(TrustSafetyMisconductReportEntity.class))).thenAnswer(invocation -> {
            TrustSafetyMisconductReportEntity saved = invocation.getArgument(0);
            saved.setId(12L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });

        UserVisibleReportResponse response = reportService.submitReport(request, candidateUser);

        assertNotNull(response);
        verify(reportRepository).save(argThat(entity ->
                "HIGH".equals(entity.getPriority()) &&
                "SENSITIVE_INFO_HARVESTING".equals(entity.getUrgencyIndicator())
        ));
    }

    @Test
    @DisplayName("Test 4: Duplicate Detection Flags Duplicate Signal Without Auto-Dismissal")
    void testDuplicateDetectionRetention() {
        authenticateAs(candidateUser);

        SubmitMisconductReportRequest request = SubmitMisconductReportRequest.builder()
                .reportType("HARASSMENT")
                .reportCategory("REPEATED_UNWANTED_CONTACT")
                .targetType("USER")
                .targetId(505L)
                .description("Sending spam messages.")
                .goodFaithConfirmed(true)
                .build();

        TrustSafetyMisconductReportEntity previousReport = TrustSafetyMisconductReportEntity.builder()
                .id(1L)
                .reportReference("MCR-2026-1001")
                .build();

        // Simulate duplicate exists within 7 days
        when(reportRepository.findPotentialDuplicates(any(), any(), any(), any(), any()))
                .thenReturn(List.of(previousReport));

        when(reportRepository.save(any(TrustSafetyMisconductReportEntity.class))).thenAnswer(invocation -> {
            TrustSafetyMisconductReportEntity saved = invocation.getArgument(0);
            saved.setId(13L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });

        UserVisibleReportResponse response = reportService.submitReport(request, candidateUser);

        assertNotNull(response);
        verify(reportRepository).save(argThat(entity ->
                Boolean.TRUE.equals(entity.getIsDuplicate()) &&
                Long.valueOf(1L).equals(entity.getDuplicateOfReportId()) &&
                // Retained in SUBMITTED state for investigator review rather than discarded!
                "SUBMITTED".equals(entity.getStatus())
        ));
    }

    @Test
    @DisplayName("Test 5: Reporter Privacy & Cross-User Isolation")
    void testReporterIsolationCanViewOnlyOwnReports() {
        authenticateAs(candidateUser); // User 101

        TrustSafetyMisconductReportEntity otherUserReport = TrustSafetyMisconductReportEntity.builder()
                .id(99L)
                .reportReference("MCR-2026-9999")
                .reporterUserId(102L) // Belongs to user 102
                .description("Private report by another user")
                .build();

        when(reportRepository.findById(99L)).thenReturn(Optional.of(otherUserReport));

        // Candidate 101 attempts to inspect Candidate 102's report -> blocked!
        assertThrows(AccessDeniedException.class, () ->
                reportService.getMyReportById(99L, candidateUser)
        );
    }

    @Test
    @DisplayName("Test 6: Auditor Zero-Mutation Guard Blocks Auditor Mutation")
    void testAuditorZeroMutationGuard() {
        authenticateAs(auditorUser);

        RecordTriageDecisionRequest triageRequest = RecordTriageDecisionRequest.builder()
                .decision("CLOSE_AFTER_REVIEW")
                .decisionReason("Auditor closing case")
                .build();

        // Auditor cannot record triage decision
        assertThrows(AccessDeniedException.class, () ->
                triageService.recordTriageDecision(1L, triageRequest, auditorUser)
        );

        // Auditor cannot add internal note
        AddReportNoteRequest noteRequest = AddReportNoteRequest.builder()
                .noteText("Auditor note")
                .build();
        assertThrows(AccessDeniedException.class, () ->
                triageService.addInternalNote(1L, noteRequest, auditorUser)
        );

        // Auditor cannot request additional info
        CreateReportInfoRequest infoRequest = CreateReportInfoRequest.builder()
                .questionText("Auditor question")
                .build();
        assertThrows(AccessDeniedException.class, () ->
                triageService.requestAdditionalInfo(1L, infoRequest, auditorUser)
        );
    }

    @Test
    @DisplayName("Test 7: Record Triage Decision Adjudication")
    void testRecordTriageDecision() {
        authenticateAs(specialistUser);

        TrustSafetyMisconductReportEntity report = TrustSafetyMisconductReportEntity.builder()
                .id(20L)
                .reportReference("MCR-2026-0020")
                .status("AWAITING_TRIAGE")
                .userVisibleStatus("RECEIVED")
                .priority("STANDARD")
                .build();

        when(reportRepository.findById(20L)).thenReturn(Optional.of(report));
        when(reportRepository.save(any(TrustSafetyMisconductReportEntity.class))).thenAnswer(i -> i.getArgument(0));

        RecordTriageDecisionRequest request = RecordTriageDecisionRequest.builder()
                .decision("ACCEPT_FOR_REVIEW")
                .decisionReason("Sufficient prima facie evidence to warrant specialist inquiry.")
                .build();

        MisconductReportTriageResponse response = triageService.recordTriageDecision(20L, request, specialistUser);

        assertNotNull(response);
        assertEquals("UNDER_REVIEW", response.getStatus());
        assertEquals("UNDER_REVIEW", response.getUserVisibleStatus());

        verify(triageDecisionRepository, times(1)).save(any(TrustSafetyReportTriageDecisionEntity.class));
        verify(auditService, times(1)).recordAuditEvent(any(), eq("MCR-2026-0020"), eq("TRIAGE_DECISION_RECORDED"), any(), eq("UNDER_REVIEW"), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Test 8: Link Report to Module 71 TSI Case & Module 72 Case")
    void testLinkInvestigationToModule71And72() {
        authenticateAs(specialistUser);

        TrustSafetyMisconductReportEntity report = TrustSafetyMisconductReportEntity.builder()
                .id(30L)
                .reportReference("MCR-2026-0030")
                .status("UNDER_REVIEW")
                .build();

        TrustSafetyInvestigationEntity tsiCase = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0001")
                .build();

        when(reportRepository.findById(30L)).thenReturn(Optional.of(report));
        when(investigationRepository.findById(1L)).thenReturn(Optional.of(tsiCase));
        when(reportRepository.save(any(TrustSafetyMisconductReportEntity.class))).thenAnswer(i -> i.getArgument(0));

        LinkInvestigationRequest request = LinkInvestigationRequest.builder()
                .investigationId(1L)
                .module72InvestigationId(5L)
                .linkReason("Matches recruiter credential stuffing pattern")
                .build();

        MisconductReportTriageResponse response = triageService.linkInvestigation(30L, request, specialistUser);

        assertNotNull(response);
        assertEquals("LINKED_TO_INVESTIGATION", response.getStatus());
        assertEquals(1L, response.getInvestigationId());
        assertEquals("TSI-2026-0001", response.getInvestigationReference());
        assertEquals(5L, response.getModule72InvestigationId());
    }

    @Test
    @DisplayName("Test 9: Additional Info Request and Response Lifecycle")
    void testAdditionalInfoRequestAndResponseLifecycle() {
        // Step 1: Specialist requests additional info
        authenticateAs(specialistUser);

        TrustSafetyMisconductReportEntity report = TrustSafetyMisconductReportEntity.builder()
                .id(40L)
                .reportReference("MCR-2026-0040")
                .reporterUserId(101L)
                .status("UNDER_REVIEW")
                .userVisibleStatus("UNDER_REVIEW")
                .build();

        when(reportRepository.findById(40L)).thenReturn(Optional.of(report));
        when(infoRequestRepository.save(any(TrustSafetyReportInfoRequestEntity.class))).thenAnswer(i -> {
            TrustSafetyReportInfoRequestEntity saved = i.getArgument(0);
            saved.setId(100L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });

        CreateReportInfoRequest req = CreateReportInfoRequest.builder()
                .questionText("Could you provide the date and platform on which the interview was conducted?")
                .build();

        ReportInfoRequestResponse infoRes = triageService.requestAdditionalInfo(40L, req, specialistUser);

        assertNotNull(infoRes);
        assertEquals("ADDITIONAL_INFO_REQUESTED", report.getStatus());
        assertEquals("INFORMATION_REQUESTED", report.getUserVisibleStatus());

        // Step 2: Candidate responds to info request
        authenticateAs(candidateUser);

        TrustSafetyReportInfoRequestEntity pendingRequest = TrustSafetyReportInfoRequestEntity.builder()
                .id(100L)
                .reportId(40L)
                .reportReference("MCR-2026-0040")
                .questionText("Could you provide the date and platform?")
                .isResponded(false)
                .build();

        when(infoRequestRepository.findById(100L)).thenReturn(Optional.of(pendingRequest));
        when(infoRequestRepository.save(any(TrustSafetyReportInfoRequestEntity.class))).thenAnswer(i -> i.getArgument(0));

        RespondToInfoRequest respPayload = RespondToInfoRequest.builder()
                .responseText("It was on November 12th via Zoom video conference.")
                .build();

        ReportInfoRequestResponse answeredRes = reportService.respondToInfoRequest(40L, 100L, respPayload, candidateUser);

        assertNotNull(answeredRes);
        assertTrue(answeredRes.getIsResponded());
        assertEquals("It was on November 12th via Zoom video conference.", answeredRes.getResponseText());
        assertEquals("UNDER_REVIEW", report.getUserVisibleStatus());
    }

    @Test
    @DisplayName("Test 10: Separation of Duties Blocks Requester from Self-Approving Recommendation")
    void testProtectiveRecommendationSeparationOfDuties() {
        // Specialist 201 creates recommendation
        authenticateAs(specialistUser);

        TrustSafetyMisconductRecommendationEntity rec = TrustSafetyMisconductRecommendationEntity.builder()
                .id(1L)
                .reportId(50L)
                .reportReference("MCR-2026-0050")
                .recommendationType("REFER_JOB_FOR_MODERATION")
                .justification("Job posting suspected of scam solicitations")
                .targetType("JOB_POSTING")
                .targetId(7701L)
                .status("SUBMITTED")
                .requestedById("201") // Specialist 201 requested
                .requestedByName("Alex Vance")
                .build();

        when(recommendationRepository.findById(1L)).thenReturn(Optional.of(rec));

        ReviewMisconductRecommendationRequest reviewReq = ReviewMisconductRecommendationRequest.builder()
                .approved(true)
                .reviewNotes("Self approval attempt")
                .build();

        // Specialist 201 attempts self-approval -> blocked by Separation of Duties!
        assertThrows(AccessDeniedException.class, () ->
                recommendationService.reviewRecommendation(1L, reviewReq, specialistUser)
        );

        // Manager 202 (independent reviewer) reviews recommendation -> allowed!
        authenticateAs(managerUser);
        when(recommendationRepository.save(any(TrustSafetyMisconductRecommendationEntity.class))).thenAnswer(i -> i.getArgument(0));

        MisconductRecommendationResponse approved = recommendationService.reviewRecommendation(1L, reviewReq, managerUser);
        assertNotNull(approved);
        assertEquals("APPROVED", approved.getStatus());
        assertEquals("202", approved.getReviewedById());
    }
}
