package com.hyrrapp.modules.support.technical.troubleshooting;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticCaseActivityEntity;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticCaseEntity;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticCaseActivityRepository;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticCaseRepository;
import com.hyrrapp.modules.support.technical.troubleshooting.dto.*;
import com.hyrrapp.modules.support.technical.troubleshooting.entity.*;
import com.hyrrapp.modules.support.technical.troubleshooting.repository.*;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import com.hyrrapp.modules.support.technical.troubleshooting.service.DiagnosticTroubleshootingServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DiagnosticTroubleshootingServiceTest {

    @Mock
    private SupportDiagnosticErrorObservationRepository errorRepo;

    @Mock
    private SupportTroubleshootingPlaybookRepository playbookRepo;

    @Mock
    private SupportTroubleshootingPlaybookStepRepository playbookStepRepo;

    @Mock
    private SupportTroubleshootingAttemptRepository attemptRepo;

    @Mock
    private SupportTroubleshootingStepResultRepository stepResultRepo;

    @Mock
    private SupportDiagnosticCaseRepository caseRepo;

    @Mock
    private SupportDiagnosticCaseActivityRepository caseActivityRepo;

    @Spy
    private DiagnosticSecretSanitizer sanitizer = new DiagnosticSecretSanitizer();

    @InjectMocks
    private DiagnosticTroubleshootingServiceImpl troubleshootingService;

    private SupportDiagnosticCaseEntity sampleCase;
    private SupportTroubleshootingPlaybookEntity samplePlaybook;
    private SupportTroubleshootingPlaybookStepEntity sampleStep;
    private SupportTroubleshootingAttemptEntity sampleAttempt;

    @BeforeEach
    void setUp() {
        sampleCase = SupportDiagnosticCaseEntity.builder()
                .id(1L)
                .caseId("CASE-TECH-1001")
                .caseReference("TC-2026-00001")
                .ticketReference("TICK-2026-00001")
                .title("Intermittent TLS timeout")
                .description("Webhook timeout")
                .category("INTEGRATION_FAILURE")
                .severity("HIGH")
                .priority("P2")
                .status("OPEN")
                .environment("PRODUCTION")
                .reproductionStatus("NOT_ATTEMPTED")
                .build();

        samplePlaybook = SupportTroubleshootingPlaybookEntity.builder()
                .id(1L)
                .playbookId("PB-AUTH-401")
                .title("Authentication & Token Validation Playbook")
                .description("Check JWT expiration and claims")
                .category("AUTHENTICATION_FAILURE")
                .applicableStatus("401")
                .version(1)
                .isActive(true)
                .build();

        sampleStep = SupportTroubleshootingPlaybookStepEntity.builder()
                .id(1L)
                .stepId("STEP-AUTH-1")
                .playbookId("PB-AUTH-401")
                .stepOrder(1)
                .title("Inspect Authorization Header")
                .instruction("Check format Bearer <token>")
                .expectedObservation("Header contains Bearer format")
                .verificationType("HEADER_CHECK")
                .build();

        sampleAttempt = SupportTroubleshootingAttemptEntity.builder()
                .id(1L)
                .attemptId("ATTEMPT-TEST-001")
                .caseId("CASE-TECH-1001")
                .playbookId("PB-AUTH-401")
                .playbookVersion(1)
                .category("AUTHENTICATION_FAILURE")
                .status("IN_PROGRESS")
                .initiatingEngineerId("eng-john")
                .initiatingEngineerName("John Doe")
                .startedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Record error observation sanitizes secrets and generates correlationId if blank")
    void recordErrorObservation_SanitizesSecretsAndGeneratesIds() {
        CreateErrorObservationRequest request = CreateErrorObservationRequest.builder()
                .category("AUTHENTICATION_FAILURE")
                .httpStatus(401)
                .httpMethod("POST")
                .endpointTemplate("/api/v1/auth/login")
                .serviceComponent("auth-service")
                .errorSummary("Login failed with Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0In0.xyz")
                .rawDetails("{\"password\": \"secret123\", \"token\": \"eyJhbGciOiJIUzI1NiJ9.abc.def\"}")
                .environment("PRODUCTION")
                .severity("HIGH")
                .build();

        when(errorRepo.save(any(SupportDiagnosticErrorObservationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DiagnosticErrorObservationDto dto = troubleshootingService.recordErrorObservation(request, "admin");

        assertNotNull(dto);
        assertNotNull(dto.getErrorId());
        assertNotNull(dto.getCorrelationId());
        assertTrue(dto.getCorrelationId().startsWith("corr-"));
        assertFalse(dto.getErrorSummary().contains("eyJhbGciOiJIUzI1NiJ9"));
        assertTrue(dto.getErrorSummary().contains("[REDACTED_JWT]"));
        assertFalse(dto.getSanitizedDetails().contains("secret123"));
        assertTrue(dto.getSanitizedDetails().contains("[REDACTED]"));
    }

    @Test
    @DisplayName("Record error observation associates case when caseId is valid")
    void recordErrorObservation_ValidatesCaseIdExistence() {
        CreateErrorObservationRequest request = CreateErrorObservationRequest.builder()
                .caseId("CASE-TECH-1001")
                .category("INTEGRATION_FAILURE")
                .httpStatus(504)
                .serviceComponent("gateway")
                .errorSummary("Gateway timeout")
                .build();

        when(caseRepo.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(errorRepo.save(any(SupportDiagnosticErrorObservationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DiagnosticErrorObservationDto dto = troubleshootingService.recordErrorObservation(request, "admin");
        assertNotNull(dto);
        assertEquals("ASSOCIATED", dto.getStatus());
        assertEquals("CASE-TECH-1001", dto.getCaseId());
    }

    @Test
    @DisplayName("Search errors delegates to repository with pagination")
    void searchErrors_DelegatesToRepository() {
        SupportDiagnosticErrorObservationEntity obs = SupportDiagnosticErrorObservationEntity.builder()
                .errorId("ERR-01")
                .category("API_REQUEST_FAILURE")
                .errorSummary("Timeout")
                .serviceComponent("gateway")
                .correlationId("corr-123")
                .build();

        Page<SupportDiagnosticErrorObservationEntity> paged = new PageImpl<>(List.of(obs));
        when(errorRepo.searchErrors(eq("API_REQUEST_FAILURE"), isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(paged);

        Page<DiagnosticErrorObservationDto> result = troubleshootingService.searchErrors("API_REQUEST_FAILURE", null, null, null, null, null, PageRequest.of(0, 10));
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("ERR-01", result.getContent().get(0).getErrorId());
    }

    @Test
    @DisplayName("Get error observation returns DTO when found")
    void getErrorObservation_Found() {
        SupportDiagnosticErrorObservationEntity obs = SupportDiagnosticErrorObservationEntity.builder()
                .errorId("ERR-01")
                .category("API_REQUEST_FAILURE")
                .errorSummary("Timeout")
                .serviceComponent("gateway")
                .correlationId("corr-123")
                .build();

        when(errorRepo.findByErrorId("ERR-01")).thenReturn(Optional.of(obs));
        DiagnosticErrorObservationDto dto = troubleshootingService.getErrorObservation("ERR-01");
        assertNotNull(dto);
        assertEquals("ERR-01", dto.getErrorId());
    }

    @Test
    @DisplayName("Get error observation throws ResourceNotFoundException when missing")
    void getErrorObservation_NotFoundThrowsException() {
        when(errorRepo.findByErrorId("ERR-MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> troubleshootingService.getErrorObservation("ERR-MISSING"));
    }

    @Test
    @DisplayName("Associate error with case updates status and records audit activity")
    void associateErrorWithCase_Success_RecordsActivity() {
        SupportDiagnosticErrorObservationEntity obs = SupportDiagnosticErrorObservationEntity.builder()
                .errorId("ERR-01")
                .category("API_REQUEST_FAILURE")
                .errorSummary("Gateway timeout")
                .serviceComponent("gateway")
                .correlationId("corr-123")
                .status("UNRESOLVED")
                .build();

        when(errorRepo.findByErrorId("ERR-01")).thenReturn(Optional.of(obs));
        when(caseRepo.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(errorRepo.save(any(SupportDiagnosticErrorObservationEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        DiagnosticErrorObservationDto dto = troubleshootingService.associateErrorWithCase(
                "ERR-01", "CASE-TECH-1001", "eng-john", "John Doe", "ROLE_TECHNICAL_SUPPORT_ENGINEER"
        );

        assertNotNull(dto);
        assertEquals("CASE-TECH-1001", dto.getCaseId());
        assertEquals("ASSOCIATED", dto.getStatus());

        verify(caseActivityRepo).save(argThat(act ->
                act.getActivityType().equals("ERROR_ASSOCIATED") &&
                act.getCaseId().equals("CASE-TECH-1001")
        ));
    }

    @Test
    @DisplayName("Start troubleshooting attempt initiates session and records activity")
    void startTroubleshootingAttempt_Success_RecordsActivity() {
        StartTroubleshootingAttemptRequest request = StartTroubleshootingAttemptRequest.builder()
                .caseId("CASE-TECH-1001")
                .playbookId("PB-AUTH-401")
                .build();

        when(caseRepo.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(playbookRepo.findByPlaybookIdAndIsActiveTrue("PB-AUTH-401")).thenReturn(Optional.of(samplePlaybook));
        when(attemptRepo.existsByCaseIdAndPlaybookIdAndStatus("CASE-TECH-1001", "PB-AUTH-401", "IN_PROGRESS")).thenReturn(false);
        when(attemptRepo.save(any(SupportTroubleshootingAttemptEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        TroubleshootingAttemptDto dto = troubleshootingService.startTroubleshootingAttempt(request, "eng-john", "John Doe");

        assertNotNull(dto);
        assertNotNull(dto.getAttemptId());
        assertEquals("IN_PROGRESS", dto.getStatus());
        assertEquals("PB-AUTH-401", dto.getPlaybookId());

        verify(caseActivityRepo).save(argThat(act ->
                act.getActivityType().equals("TROUBLESHOOTING_ATTEMPT_STARTED") &&
                act.getCaseId().equals("CASE-TECH-1001")
        ));
    }

    @Test
    @DisplayName("Start troubleshooting attempt blocks duplicate in-progress attempt (Idempotency Guard)")
    void startTroubleshootingAttempt_AlreadyInProgress_ThrowsIllegalStateException() {
        StartTroubleshootingAttemptRequest request = StartTroubleshootingAttemptRequest.builder()
                .caseId("CASE-TECH-1001")
                .playbookId("PB-AUTH-401")
                .build();

        when(caseRepo.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(playbookRepo.findByPlaybookIdAndIsActiveTrue("PB-AUTH-401")).thenReturn(Optional.of(samplePlaybook));
        when(attemptRepo.existsByCaseIdAndPlaybookIdAndStatus("CASE-TECH-1001", "PB-AUTH-401", "IN_PROGRESS")).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> troubleshootingService.startTroubleshootingAttempt(request, "eng-john", "John Doe"));
    }

    @Test
    @DisplayName("Record step result validates outcome and sanitizes engineer notes")
    void recordStepResult_Success_SanitizesNotes() {
        RecordStepResultRequest request = RecordStepResultRequest.builder()
                .stepId("STEP-AUTH-1")
                .outcome("PASS")
                .engineerNotes("Observed valid Bearer header: Bearer eyJhbGciOiJIUzI1NiJ9.header.signature")
                .build();

        when(attemptRepo.findByAttemptId("ATTEMPT-TEST-001")).thenReturn(Optional.of(sampleAttempt));
        when(playbookStepRepo.findByPlaybookIdAndStepId("PB-AUTH-401", "STEP-AUTH-1")).thenReturn(Optional.of(sampleStep));
        when(stepResultRepo.findByAttemptIdAndStepId("ATTEMPT-TEST-001", "STEP-AUTH-1")).thenReturn(Optional.empty());
        when(stepResultRepo.save(any(SupportTroubleshootingStepResultEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        TroubleshootingStepResultDto dto = troubleshootingService.recordStepResult("ATTEMPT-TEST-001", request, "eng-john");

        assertNotNull(dto);
        assertEquals("PASS", dto.getOutcome());
        assertFalse(dto.getEngineerNotes().contains("eyJhbGciOiJIUzI1NiJ9"));
        assertTrue(dto.getEngineerNotes().contains("[REDACTED_JWT]"));
    }

    @Test
    @DisplayName("Record step result throws IllegalStateException if attempt is not IN_PROGRESS")
    void recordStepResult_NotInProgress_ThrowsIllegalStateException() {
        sampleAttempt.setStatus("COMPLETED");
        RecordStepResultRequest request = RecordStepResultRequest.builder()
                .stepId("STEP-AUTH-1")
                .outcome("PASS")
                .build();

        when(attemptRepo.findByAttemptId("ATTEMPT-TEST-001")).thenReturn(Optional.of(sampleAttempt));

        assertThrows(IllegalStateException.class, () -> troubleshootingService.recordStepResult("ATTEMPT-TEST-001", request, "eng-john"));
    }

    @Test
    @DisplayName("Complete troubleshooting attempt updates status, records audit, and sets reproduction status on CONFIRMED")
    void completeTroubleshootingAttempt_Success_ConfirmedUpdatesReproductionStatus() {
        CompleteTroubleshootingAttemptRequest request = CompleteTroubleshootingAttemptRequest.builder()
                .finalOutcome("CONFIRMED")
                .outcomeNotes("Verified token expiration bug")
                .build();

        when(attemptRepo.findByAttemptId("ATTEMPT-TEST-001")).thenReturn(Optional.of(sampleAttempt));
        when(attemptRepo.save(any(SupportTroubleshootingAttemptEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(caseRepo.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(caseRepo.save(any(SupportDiagnosticCaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        TroubleshootingAttemptDto dto = troubleshootingService.completeTroubleshootingAttempt(
                "ATTEMPT-TEST-001", request, "eng-john", "John Doe", "ROLE_TECHNICAL_SUPPORT_ENGINEER"
        );

        assertNotNull(dto);
        assertEquals("COMPLETED", dto.getStatus());
        assertEquals("CONFIRMED", dto.getFinalOutcome());
        assertEquals("REPRODUCED", sampleCase.getReproductionStatus());

        verify(caseActivityRepo).save(argThat(act ->
                act.getActivityType().equals("TROUBLESHOOTING_ATTEMPT_COMPLETED") &&
                act.getCaseId().equals("CASE-TECH-1001")
        ));
    }

    @Test
    @DisplayName("Complete troubleshooting attempt throws IllegalArgumentException on invalid outcome")
    void completeTroubleshootingAttempt_InvalidOutcome_ThrowsIllegalArgumentException() {
        CompleteTroubleshootingAttemptRequest request = CompleteTroubleshootingAttemptRequest.builder()
                .finalOutcome("INVALID_OUTCOME")
                .build();

        when(attemptRepo.findByAttemptId("ATTEMPT-TEST-001")).thenReturn(Optional.of(sampleAttempt));

        assertThrows(IllegalArgumentException.class, () -> troubleshootingService.completeTroubleshootingAttempt(
                "ATTEMPT-TEST-001", request, "eng-john", "John Doe", "ROLE_TECHNICAL_SUPPORT_ENGINEER"
        ));
    }

    @Test
    @DisplayName("Cancel troubleshooting attempt transitions status to CANCELLED")
    void cancelTroubleshootingAttempt_Success() {
        when(attemptRepo.findByAttemptId("ATTEMPT-TEST-001")).thenReturn(Optional.of(sampleAttempt));
        when(attemptRepo.save(any(SupportTroubleshootingAttemptEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        TroubleshootingAttemptDto dto = troubleshootingService.cancelTroubleshootingAttempt(
                "ATTEMPT-TEST-001", "Customer reported issue resolved spontaneously", "eng-john", "John Doe", "ROLE_TECHNICAL_SUPPORT_ENGINEER"
        );

        assertNotNull(dto);
        assertEquals("CANCELLED", dto.getStatus());
        assertTrue(dto.getOutcomeNotes().contains("spontaneously"));

        verify(caseActivityRepo).save(argThat(act ->
                act.getActivityType().equals("TROUBLESHOOTING_ATTEMPT_CANCELLED")
        ));
    }

    @Test
    @DisplayName("Get troubleshooting summary returns aggregated metrics")
    void getTroubleshootingSummary_AggregatesCounts() {
        when(errorRepo.count()).thenReturn(10L);
        when(errorRepo.countByStatus("UNRESOLVED")).thenReturn(4L);
        when(errorRepo.countByStatus("ASSOCIATED")).thenReturn(6L);
        when(attemptRepo.count()).thenReturn(5L);
        when(attemptRepo.countByStatus("IN_PROGRESS")).thenReturn(2L);
        when(attemptRepo.countByStatus("COMPLETED")).thenReturn(3L);

        TroubleshootingSummaryDto summary = troubleshootingService.getTroubleshootingSummary();
        assertNotNull(summary);
        assertEquals(10L, summary.getTotalErrors());
        assertEquals(4L, summary.getUnresolvedErrors());
        assertEquals(6L, summary.getAssociatedErrors());
        assertEquals(5L, summary.getTotalAttempts());
        assertEquals(2L, summary.getActiveAttempts());
        assertEquals(3L, summary.getCompletedAttempts());
    }
}
