package com.hyrrapp.modules.support.technical.reproduction;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticCaseEntity;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticEvidenceEntity;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticCaseActivityRepository;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticCaseRepository;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticEvidenceRepository;
import com.hyrrapp.modules.support.technical.reproduction.dto.*;
import com.hyrrapp.modules.support.technical.reproduction.entity.SupportBugReproductionAttemptEntity;
import com.hyrrapp.modules.support.technical.reproduction.entity.SupportBugReproductionReportEntity;
import com.hyrrapp.modules.support.technical.reproduction.entity.SupportBugReproductionStepEntity;
import com.hyrrapp.modules.support.technical.reproduction.entity.SupportEngineeringHandoffClarificationEntity;
import com.hyrrapp.modules.support.technical.reproduction.entity.SupportEngineeringHandoffEntity;
import com.hyrrapp.modules.support.technical.reproduction.repository.SupportBugReproductionAttemptRepository;
import com.hyrrapp.modules.support.technical.reproduction.repository.SupportBugReproductionReportRepository;
import com.hyrrapp.modules.support.technical.reproduction.repository.SupportBugReproductionStepRepository;
import com.hyrrapp.modules.support.technical.reproduction.repository.SupportEngineeringHandoffClarificationRepository;
import com.hyrrapp.modules.support.technical.reproduction.repository.SupportEngineeringHandoffRepository;
import com.hyrrapp.modules.support.technical.reproduction.service.BugReproductionServiceImpl;
import com.hyrrapp.modules.support.technical.reproduction.service.DiagnosticEvidenceServiceImpl;
import com.hyrrapp.modules.support.technical.reproduction.service.EngineeringHandoffServiceImpl;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DiagnosticEvidenceAndReproductionServiceTest {

    @Mock
    private SupportDiagnosticEvidenceRepository evidenceRepository;

    @Mock
    private SupportBugReproductionReportRepository reportRepository;

    @Mock
    private SupportBugReproductionStepRepository stepRepository;

    @Mock
    private SupportBugReproductionAttemptRepository attemptRepository;

    @Mock
    private SupportEngineeringHandoffRepository handoffRepository;

    @Mock
    private SupportEngineeringHandoffClarificationRepository clarificationRepository;

    @Mock
    private SupportDiagnosticCaseRepository caseRepository;

    @Mock
    private SupportDiagnosticCaseActivityRepository activityRepository;

    @Spy
    private DiagnosticSecretSanitizer secretSanitizer = new DiagnosticSecretSanitizer();

    @InjectMocks
    private DiagnosticEvidenceServiceImpl evidenceService;

    @InjectMocks
    private BugReproductionServiceImpl reproductionService;

    @InjectMocks
    private EngineeringHandoffServiceImpl handoffService;

    private UserPrincipal testEngineerPrincipal;

    @BeforeEach
    void setUp() {
        testEngineerPrincipal = new UserPrincipal(
                100L,
                "John",
                "Doe",
                "eng-john@hyrrapp.internal",
                "passwordHash",
                Role.TECHNICAL_SUPPORT_SPECIALIST,
                true,
                List.of(new SimpleGrantedAuthority("ROLE_TECHNICAL_SUPPORT_ENGINEER"))
        );
    }

    @Test
    @DisplayName("Upload Evidence - Redacts secret tokens and calculates SHA-256")
    void testUploadEvidence_RedactsSecretsAndSaves() {
        UploadEvidenceRequest request = UploadEvidenceRequest.builder()
                .caseId("CASE-TECH-1001")
                .evidenceType("LOG_SNIPPET")
                .title("Gateway authorization failure")
                .description("Client sent Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.secretpayload.sig")
                .contentPayload("{\"error\": \"Unauthorized\", \"token\": \"eyJhbGciOiJIUzI1NiJ9.secret.sig\"}")
                .fileName("gateway-access.log")
                .fileSize(1024L)
                .build();

        when(evidenceRepository.save(any(SupportDiagnosticEvidenceEntity.class))).thenAnswer(invocation -> {
            SupportDiagnosticEvidenceEntity entity = invocation.getArgument(0);
            return entity;
        });

        EvidenceDetailDto result = evidenceService.uploadEvidence(request, testEngineerPrincipal);

        assertNotNull(result);
        assertEquals("SANITIZED", result.getSanitizationStatus());
        assertFalse(result.getDescription().contains("eyJhbGciOiJIUzI1NiJ9.secretpayload.sig"));
        assertTrue(result.getDescription().contains("[REDACTED_JWT]"));
        assertNotNull(result.getChecksum());
        verify(evidenceRepository, times(1)).save(any());
        verify(activityRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("Upload Evidence - Rejects disallowed executable extensions")
    void testUploadEvidence_RejectsDisallowedExtensions() {
        UploadEvidenceRequest request = UploadEvidenceRequest.builder()
                .caseId("CASE-TECH-1001")
                .evidenceType("MALICIOUS_SCRIPT")
                .title("Suspicious script payload")
                .fileName("exploit.exe")
                .fileSize(2048L)
                .build();

        assertThrows(IllegalArgumentException.class, () -> {
            evidenceService.uploadEvidence(request, testEngineerPrincipal);
        });
    }

    @Test
    @DisplayName("Upload Evidence - Rejects file exceeding 50MB limit")
    void testUploadEvidence_RejectsOversizedFile() {
        UploadEvidenceRequest request = UploadEvidenceRequest.builder()
                .caseId("CASE-TECH-1001")
                .evidenceType("LARGE_DUMP")
                .title("Heap dump")
                .fileName("heap.hprof")
                .fileSize(60 * 1024 * 1024L) // 60MB
                .build();

        assertThrows(IllegalArgumentException.class, () -> {
            evidenceService.uploadEvidence(request, testEngineerPrincipal);
        });
    }

    @Test
    @DisplayName("Create Reproduction Report - Sanitizes inputs and saves steps")
    void testCreateReproductionReport_Success() {
        CreateReproductionStepRequest step1 = CreateReproductionStepRequest.builder()
                .actionPerformed("Call POST /api/v1/auth/login with password: SuperSecretPassword123")
                .expectedBehavior("HTTP 200 OK")
                .observedBehavior("HTTP 500 Internal Error")
                .build();

        CreateReproductionReportRequest request = CreateReproductionReportRequest.builder()
                .caseId("CASE-TECH-1001")
                .title("Intermittent TLS timeout")
                .problemSummary("Handshake hangs when authorization header is present: Bearer eyJhbGciOiJIUzI1NiJ9.token.sig")
                .steps(List.of(step1))
                .build();

        when(reportRepository.save(any(SupportBugReproductionReportEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(stepRepository.save(any(SupportBugReproductionStepEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReproductionReportDto result = reproductionService.createReproductionReport(request, testEngineerPrincipal);

        assertNotNull(result);
        assertNotNull(result.getReportId());
        assertTrue(result.getReportId().startsWith("REP-"));
        assertFalse(result.getProblemSummary().contains("eyJhbGciOiJIUzI1NiJ9.token.sig"));
        verify(reportRepository, times(1)).save(any());
        verify(stepRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("Record Reproduction Attempt - Increments attempts and auto-evaluates status")
    void testRecordReproductionAttempt_Success() {
        SupportBugReproductionReportEntity report = SupportBugReproductionReportEntity.builder()
                .reportId("REP-2026-0001")
                .caseId("CASE-TECH-1001")
                .title("TLS Timeout")
                .problemSummary("Summary")
                .reproductionOutcome("NOT_ATTEMPTED")
                .status("DRAFT")
                .attemptCount(0)
                .build();

        when(reportRepository.findByReportId("REP-2026-0001")).thenReturn(Optional.of(report));
        when(attemptRepository.save(any(SupportBugReproductionAttemptEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RecordReproductionAttemptRequest request = RecordReproductionAttemptRequest.builder()
                .outcome("REPRODUCED")
                .attemptNotes("Verified with 50 threads")
                .build();

        ReproductionAttemptDto attempt = reproductionService.recordReproductionAttempt("REP-2026-0001", request, testEngineerPrincipal);

        assertNotNull(attempt);
        assertEquals("REPRODUCED", attempt.getOutcome());
        assertEquals(1, report.getAttemptCount());
        assertEquals("VERIFIED", report.getStatus());
        verify(reportRepository, times(1)).save(report);
    }

    @Test
    @DisplayName("Evaluate Outcome - Syncs case reproduction status")
    void testEvaluateOutcome_SyncsCaseStatus() {
        SupportBugReproductionReportEntity report = SupportBugReproductionReportEntity.builder()
                .reportId("REP-2026-0001")
                .caseId("CASE-TECH-1001")
                .title("TLS Timeout")
                .problemSummary("Summary")
                .reproductionOutcome("NOT_ATTEMPTED")
                .status("DRAFT")
                .build();

        SupportDiagnosticCaseEntity caseEntity = SupportDiagnosticCaseEntity.builder()
                .caseId("CASE-TECH-1001")
                .reproductionStatus("NOT_ATTEMPTED")
                .build();

        when(reportRepository.findByReportId("REP-2026-0001")).thenReturn(Optional.of(report));
        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(caseEntity));
        when(reportRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ReproductionReportDto result = reproductionService.evaluateOutcome("REP-2026-0001", "REPRODUCED", "Confirmed across multiple runs", testEngineerPrincipal);

        assertNotNull(result);
        assertEquals("REPRODUCED", report.getReproductionOutcome());
        assertEquals("VERIFIED", report.getStatus());
        assertEquals("REPRODUCED", caseEntity.getReproductionStatus());
        verify(caseRepository, times(1)).save(caseEntity);
    }

    @Test
    @DisplayName("Engineering Handoff Readiness - Scores 90/100 and passes when fully populated")
    void testHandoffReadiness_FullyPopulated() {
        SupportEngineeringHandoffEntity entity = SupportEngineeringHandoffEntity.builder()
                .handoffId("ENG-HO-1001")
                .caseId("CASE-TECH-1001")
                .title("Upstream TLS Handshake Timeout")
                .problemSummary("NGINX upstream SSL handshake drops under burst load")
                .userBusinessImpact("Drop rate of 15% during peak webhook deliveries")
                .expectedBehavior("Handshake completes within 200ms")
                .observedBehavior("Handshake hangs and drops after 30s")
                .reproductionInstructions("Run ApacheBench with 50 concurrency against /webhook")
                .targetEngineeringTeam("Platform Infrastructure")
                .environment("PRODUCTION")
                .appVersion("v2.14.0")
                .status("DRAFT")
                .build();

        when(handoffRepository.findByHandoffId("ENG-HO-1001")).thenReturn(Optional.of(entity));
        when(evidenceRepository.countByCaseId("CASE-TECH-1001")).thenReturn(2L);

        HandoffReadinessDto readiness = handoffService.evaluateReadiness("ENG-HO-1001");

        assertNotNull(readiness);
        assertEquals(100, readiness.getScore());
        assertTrue(readiness.getIsReady());
        assertTrue(readiness.getBlockers().isEmpty());
    }

    @Test
    @DisplayName("Engineering Handoff Readiness - Fails submission when score below 70")
    void testSubmitHandoff_FailsWhenBlockersExist() {
        SupportEngineeringHandoffEntity entity = SupportEngineeringHandoffEntity.builder()
                .handoffId("ENG-HO-1002")
                .caseId("CASE-TECH-1002")
                .title("Incomplete handoff")
                .problemSummary("") // Missing -> blocker!
                .userBusinessImpact("Users affected")
                .targetEngineeringTeam("") // Missing -> blocker!
                .status("DRAFT")
                .build();

        when(handoffRepository.findByHandoffId("ENG-HO-1002")).thenReturn(Optional.of(entity));

        assertThrows(IllegalStateException.class, () -> {
            handoffService.submitHandoff("ENG-HO-1002", testEngineerPrincipal);
        });
    }

    @Test
    @DisplayName("Handoff Clarification Cycle - Transitions to AWAITING_CLARIFICATION and back to CLARIFICATION_PROVIDED")
    void testClarificationCycle() {
        SupportEngineeringHandoffEntity handoff = SupportEngineeringHandoffEntity.builder()
                .handoffId("ENG-HO-1003")
                .caseId("CASE-TECH-1001")
                .title("Handoff title")
                .status("SUBMITTED")
                .build();

        when(handoffRepository.findByHandoffId("ENG-HO-1003")).thenReturn(Optional.of(handoff));
        when(clarificationRepository.save(any(SupportEngineeringHandoffClarificationEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. Engineering asks question
        RequestClarificationRequest qReq = new RequestClarificationRequest("Can you provide the packet capture from edge?");
        HandoffClarificationDto clarif = handoffService.requestClarification("ENG-HO-1003", qReq, testEngineerPrincipal);

        assertNotNull(clarif);
        assertEquals("PENDING", clarif.getStatus());
        assertEquals("AWAITING_CLARIFICATION", handoff.getStatus());

        // 2. Support responds
        SupportEngineeringHandoffClarificationEntity clarifEntity = SupportEngineeringHandoffClarificationEntity.builder()
                .clarificationId(clarif.getClarificationId())
                .handoffId("ENG-HO-1003")
                .question(clarif.getQuestion())
                .status("PENDING")
                .build();

        when(clarificationRepository.findByClarificationId(clarif.getClarificationId())).thenReturn(Optional.of(clarifEntity));
        when(clarificationRepository.countByHandoffIdAndStatus("ENG-HO-1003", "PENDING")).thenReturn(0L);

        RespondClarificationRequest rReq = new RespondClarificationRequest("Attached PCAP capture as EVID-TECH-1002", "EVID-TECH-1002");
        HandoffClarificationDto answered = handoffService.respondToClarification(clarif.getClarificationId(), rReq, testEngineerPrincipal);

        assertEquals("ANSWERED", answered.getStatus());
        assertEquals("CLARIFICATION_PROVIDED", handoff.getStatus());
    }

    @Test
    @DisplayName("Handoff Acceptance and Completion Workflow")
    void testAcceptAndCompleteHandoff() {
        SupportEngineeringHandoffEntity handoff = SupportEngineeringHandoffEntity.builder()
                .handoffId("ENG-HO-1004")
                .caseId("CASE-TECH-1001")
                .title("Handoff title")
                .status("SUBMITTED")
                .build();

        when(handoffRepository.findByHandoffId("ENG-HO-1004")).thenReturn(Optional.of(handoff));
        when(handoffRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Accept
        EngineeringHandoffDto accepted = handoffService.acceptHandoff("ENG-HO-1004", "eng-lead-01", "Lead Dev", testEngineerPrincipal);
        assertEquals("ACCEPTED", accepted.getStatus());
        assertEquals("eng-lead-01", handoff.getTargetAssigneeId());

        // Complete
        CompleteHandoffRequest completeReq = new CompleteHandoffRequest("PR #482 deployed to staging", "Fixed keepalive buffer");
        EngineeringHandoffDto completed = handoffService.completeHandoff("ENG-HO-1004", completeReq, testEngineerPrincipal);
        assertEquals("RESOLVED", completed.getStatus());
        assertEquals("PR #482 deployed to staging", handoff.getResolutionReference());
    }
}
