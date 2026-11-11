package com.hyrrapp.modules.referral.superadmin.fraud.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.fraudqueue.dto.*;
import com.hyrrapp.modules.fraudqueue.model.CasePriority;
import com.hyrrapp.modules.fraudqueue.model.CaseStatus;
import com.hyrrapp.modules.fraudqueue.model.DecisionType;
import com.hyrrapp.modules.fraudqueue.model.NoteType;
import com.hyrrapp.modules.fraudqueue.model.SubjectType;
import com.hyrrapp.modules.referral.superadmin.fraud.dto.*;
import com.hyrrapp.modules.referral.superadmin.fraud.service.SuperAdminReferralFraudInvestigationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 83: Super Admin Referral Fraud Investigation Controller Tests")
class SuperAdminReferralFraudInvestigationControllerTest {

    @Mock
    private SuperAdminReferralFraudInvestigationService investigationService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        SuperAdminReferralFraudInvestigationController controller =
                new SuperAdminReferralFraudInvestigationController(investigationService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("Class-level security enforces SUPER_ADMIN role or REFERRAL_FRAUD_INVESTIGATE authority")
    void shouldEnforceSuperAdminSecurityAnnotation() {
        PreAuthorize preAuth = SuperAdminReferralFraudInvestigationController.class.getAnnotation(PreAuthorize.class);
        assertThat(preAuth).isNotNull();
        assertThat(preAuth.value()).contains("hasRole('SUPER_ADMIN')");
        assertThat(preAuth.value()).contains("hasAuthority('REFERRAL_FRAUD_INVESTIGATE')");
    }

    @Test
    @DisplayName("GET /metrics returns 200 with investigation metrics")
    void shouldReturnInvestigationMetrics() throws Exception {
        FraudQueueMetricsDto metrics = FraudQueueMetricsDto.builder()
                .totalCases(45L)
                .openCases(25L)
                .underInvestigationCases(12L)
                .pendingDecisionCases(5L)
                .resolvedCases(20L)
                .criticalPriorityCases(3L)
                .highPriorityCases(8L)
                .totalEnforcementsProposed(2L)
                .statusDistribution(Map.of("NEW", 8L, "INVESTIGATING", 12L, "RESOLVED", 20L))
                .priorityDistribution(Map.of("CRITICAL", 3L, "HIGH", 8L, "MEDIUM", 34L))
                .build();

        when(investigationService.getInvestigationMetrics()).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/superadmin/referrals/investigations/metrics")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalCases").value(45))
                .andExpect(jsonPath("$.data.openCases").value(25))
                .andExpect(jsonPath("$.data.criticalPriorityCases").value(3));
    }

    @Test
    @DisplayName("GET /cases returns 200 with paginated investigation cases")
    void shouldSearchAndReturnPaginatedCases() throws Exception {
        InvestigationCaseDto caseDto = InvestigationCaseDto.builder()
                .id(1L)
                .caseReference("FRC-TEST-001")
                .companyId(10L)
                .subjectType(SubjectType.REFERRAL_SUBMISSION)
                .subjectId("REF-501")
                .referralId(501L)
                .priority(CasePriority.HIGH)
                .status(CaseStatus.INVESTIGATING)
                .investigationObjective("Candidate attribution conflict investigation")
                .riskScore(75)
                .riskCategory("HIGH")
                .build();

        when(investigationService.searchCases(any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(caseDto), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/superadmin/referrals/investigations/cases")
                        .param("status", "INVESTIGATING")
                        .param("priority", "HIGH")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].caseReference").value("FRC-TEST-001"))
                .andExpect(jsonPath("$.data.content[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.data.content[0].riskScore").value(75));
    }

    @Test
    @DisplayName("GET /cases/{caseReference} returns 200 with case detail")
    void shouldReturnCaseDetail() throws Exception {
        InvestigationCaseDetailDto detail = InvestigationCaseDetailDto.builder()
                .investigationCase(InvestigationCaseDto.builder()
                        .id(1L)
                        .caseReference("FRC-TEST-001")
                        .status(CaseStatus.INVESTIGATING)
                        .priority(CasePriority.HIGH)
                        .build())
                .alerts(Collections.emptyList())
                .notes(List.of(CaseNoteDto.builder()
                        .id(10L)
                        .authorEmail("admin@hyrrapp.com")
                        .content("Reviewing candidate referral timestamp evidence")
                        .noteType(NoteType.ANALYSIS)
                        .createdAt(LocalDateTime.now())
                        .build()))
                .decisions(Collections.emptyList())
                .build();

        when(investigationService.getCaseDetail("FRC-TEST-001")).thenReturn(detail);

        mockMvc.perform(get("/api/v1/superadmin/referrals/investigations/cases/FRC-TEST-001")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.investigationCase.caseReference").value("FRC-TEST-001"))
                .andExpect(jsonPath("$.data.notes[0].content").value("Reviewing candidate referral timestamp evidence"));
    }

    @Test
    @DisplayName("GET /cases/{caseReference}/evidence returns 200 with defensible dossier")
    void shouldReturnCaseEvidenceDossier() throws Exception {
        CaseEvidenceDossierDto dossier = CaseEvidenceDossierDto.builder()
                .caseReference("FRC-TEST-001")
                .companyId(10L)
                .priority("HIGH")
                .status("INVESTIGATING")
                .riskScore(75)
                .riskCategory("HIGH")
                .referralEvidence(CaseEvidenceDossierDto.ReferralEvidenceDto.builder()
                        .referralId(501L)
                        .companyId(10L)
                        .candidateMaskedName("Jane D.")
                        .submissionStatus("SUBMITTED")
                        .lifecycleStatus("IN_RECRUITMENT")
                        .eligibilityStatus("ELIGIBLE")
                        .build())
                .ledgerTransactions(List.of(CaseEvidenceDossierDto.LedgerTransactionEvidenceDto.builder()
                        .transactionReference("TX-LEDGER-001")
                        .transactionType("REFERRAL_CREDIT_AWARD")
                        .creditQuantity(new BigDecimal("500.00"))
                        .unit("HC")
                        .build()))
                .detectedRiskSignals(List.of(CaseEvidenceDossierDto.DetectedRiskSignalDto.builder()
                        .signalCode("ATTRIBUTION_CONFLICT")
                        .title("Candidate Attribution Conflict Detected")
                        .severity("MEDIUM")
                        .neutralLabel("Attribution Conflict")
                        .authoritativeSource("referral_attribution_conflicts")
                        .build()))
                .build();

        when(investigationService.getCaseEvidenceDossier("FRC-TEST-001")).thenReturn(dossier);

        mockMvc.perform(get("/api/v1/superadmin/referrals/investigations/cases/FRC-TEST-001/evidence")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.caseReference").value("FRC-TEST-001"))
                .andExpect(jsonPath("$.data.referralEvidence.candidateMaskedName").value("Jane D."))
                .andExpect(jsonPath("$.data.ledgerTransactions[0].unit").value("HC"))
                .andExpect(jsonPath("$.data.detectedRiskSignals[0].neutralLabel").value("Attribution Conflict"));
    }

    @Test
    @DisplayName("POST /cases creates case and returns 201 Created")
    void shouldCreateInvestigationCase() throws Exception {
        CreateCaseRequest request = CreateCaseRequest.builder()
                .companyId(10L)
                .subjectType(SubjectType.REFERRAL_SUBMISSION)
                .subjectId("REF-502")
                .referralId(502L)
                .priority(CasePriority.HIGH)
                .investigationObjective("Manual audit for abnormal referral volume")
                .riskScore(60)
                .build();

        InvestigationCaseDto created = InvestigationCaseDto.builder()
                .id(2L)
                .caseReference("FRC-MANUAL-002")
                .companyId(10L)
                .subjectType(SubjectType.REFERRAL_SUBMISSION)
                .subjectId("REF-502")
                .referralId(502L)
                .priority(CasePriority.HIGH)
                .status(CaseStatus.NEW)
                .build();

        when(investigationService.createCase(any(), any())).thenReturn(created);

        mockMvc.perform(post("/api/v1/superadmin/referrals/investigations/cases")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.caseReference").value("FRC-MANUAL-002"))
                .andExpect(jsonPath("$.data.status").value("NEW"));
    }

    @Test
    @DisplayName("POST /cases/detect-risks runs deterministic sweep and returns 200")
    void shouldRunRiskDetectionSweep() throws Exception {
        RiskDetectionSweepResultDto sweepResult = RiskDetectionSweepResultDto.builder()
                .scannedReferralsCount(120L)
                .flaggedAnomaliesCount(5L)
                .newCasesCreatedCount(3L)
                .existingCasesSkippedCount(2L)
                .detectedSignalsSummary(Map.of("ATTRIBUTION_CONFLICT", 3L, "DATA_INTEGRITY_DEFECT", 2L))
                .summary("Sweep completed successfully.")
                .build();

        when(investigationService.runDeterministicRiskDetectionSweep(any())).thenReturn(sweepResult);

        mockMvc.perform(post("/api/v1/superadmin/referrals/investigations/cases/detect-risks")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.newCasesCreatedCount").value(3))
                .andExpect(jsonPath("$.data.flaggedAnomaliesCount").value(5));
    }

    @Test
    @DisplayName("POST /cases/{caseReference}/assign assigns case and returns 200")
    void shouldAssignCase() throws Exception {
        AdminAssignCaseRequest request = AdminAssignCaseRequest.builder()
                .assignedToUserId(99L)
                .assignedToUserEmail("investigator@hyrrapp.com")
                .assignmentNotes("Assigning for high-priority review")
                .build();

        InvestigationCaseDto updated = InvestigationCaseDto.builder()
                .caseReference("FRC-TEST-001")
                .assignedToUserId(99L)
                .status(CaseStatus.ASSIGNED)
                .build();

        when(investigationService.assignCase(eq("FRC-TEST-001"), any(), any())).thenReturn(updated);

        mockMvc.perform(post("/api/v1/superadmin/referrals/investigations/cases/FRC-TEST-001/assign")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.assignedToUserId").value(99))
                .andExpect(jsonPath("$.data.status").value("ASSIGNED"));
    }

    @Test
    @DisplayName("PATCH /cases/{caseReference}/status updates status and returns 200")
    void shouldUpdateCaseStatus() throws Exception {
        AdminUpdateCaseStatusRequest request = AdminUpdateCaseStatusRequest.builder()
                .newStatus(CaseStatus.INVESTIGATING)
                .reason("Evidence gathering initiated")
                .build();

        InvestigationCaseDto updated = InvestigationCaseDto.builder()
                .caseReference("FRC-TEST-001")
                .status(CaseStatus.INVESTIGATING)
                .build();

        when(investigationService.updateCaseStatus(eq("FRC-TEST-001"), any(), any())).thenReturn(updated);

        mockMvc.perform(patch("/api/v1/superadmin/referrals/investigations/cases/FRC-TEST-001/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("INVESTIGATING"));
    }

    @Test
    @DisplayName("POST /cases/{caseReference}/notes records note and returns 201 Created")
    void shouldAddCaseNote() throws Exception {
        AddNoteRequest request = AddNoteRequest.builder()
                .noteType(NoteType.ANALYSIS)
                .content("Verified that referral timestamps show duplicate token collision")
                .build();

        CaseNoteDto note = CaseNoteDto.builder()
                .id(15L)
                .noteType(NoteType.ANALYSIS)
                .content("Verified that referral timestamps show duplicate token collision")
                .authorEmail("admin@hyrrapp.com")
                .createdAt(LocalDateTime.now())
                .build();

        when(investigationService.addNote(eq("FRC-TEST-001"), eq(request.getContent()), eq(NoteType.ANALYSIS), any()))
                .thenReturn(note);

        mockMvc.perform(post("/api/v1/superadmin/referrals/investigations/cases/FRC-TEST-001/notes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").value("Verified that referral timestamps show duplicate token collision"));
    }

    @Test
    @DisplayName("POST /cases/{caseReference}/decisions records resolution decision and returns 201 Created")
    void shouldRecordCaseDecision() throws Exception {
        AdminResolveCaseRequest request = AdminResolveCaseRequest.builder()
                .decisionType(DecisionType.FALSE_POSITIVE)
                .rationale("Candidate referral confirmed legitimate by hiring manager; timestamps verified.")
                .evidenceConsidered("Workday interview notes and referee email headers")
                .build();

        CaseDecisionDto decision = CaseDecisionDto.builder()
                .id(5L)
                .decisionReference("FCD-TEST-005")
                .decisionType(DecisionType.FALSE_POSITIVE)
                .rationale("Candidate referral confirmed legitimate by hiring manager; timestamps verified.")
                .decidedAt(LocalDateTime.now())
                .build();

        when(investigationService.recordDecision(eq("FRC-TEST-001"), any(), any())).thenReturn(decision);

        mockMvc.perform(post("/api/v1/superadmin/referrals/investigations/cases/FRC-TEST-001/decisions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.decisionReference").value("FCD-TEST-005"))
                .andExpect(jsonPath("$.data.decisionType").value("FALSE_POSITIVE"));
    }
}
