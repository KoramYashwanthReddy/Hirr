package com.hyrrapp.modules.jobs.responsiveness;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.jobs.responsiveness.controller.JobResponsivenessController;
import com.hyrrapp.modules.jobs.responsiveness.controller.RecruiterResponsivenessController;
import com.hyrrapp.modules.jobs.responsiveness.dto.*;
import com.hyrrapp.modules.jobs.responsiveness.enums.*;
import com.hyrrapp.modules.jobs.responsiveness.service.JobResponsivenessSignalService;
import com.hyrrapp.modules.jobs.responsiveness.service.RecruiterResponseCommitmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class JobResponsivenessControllerTest {

    private MockMvc publicMockMvc;
    private MockMvc recruiterMockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private JobResponsivenessSignalService responsivenessSignalService;

    @Mock
    private RecruiterResponseCommitmentService commitmentService;

    @InjectMocks
    private JobResponsivenessController jobResponsivenessController;

    @InjectMocks
    private RecruiterResponsivenessController recruiterResponsivenessController;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        publicMockMvc = MockMvcBuilders.standaloneSetup(jobResponsivenessController).build();
        recruiterMockMvc = MockMvcBuilders.standaloneSetup(recruiterResponsivenessController)
                .setCustomArgumentResolvers(new org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/jobs/{jobId}/responsiveness returns 200 with signal DTO")
    void getJobResponsiveness_returns200() throws Exception {
        JobResponsivenessSignalDto signalDto = JobResponsivenessSignalDto.builder()
                .jobId(101L)
                .companyId(500L)
                .hasDeclaredCommitment(true)
                .declaredCommitment(RecruiterResponseCommitmentDto.builder()
                        .id(1L)
                        .scope(CommitmentScope.JOB)
                        .expectedDurationValue(3)
                        .expectedDurationUnit(CommitmentDurationUnit.BUSINESS_DAYS)
                        .status(CommitmentLifecycleStatus.ACTIVE)
                        .candidateExplanation("Review within 3 business days")
                        .build())
                .hasHistoricalEvidence(true)
                .historicalEvidence(HistoricalResponsivenessEvidenceDto.builder()
                        .hasSufficientEvidence(true)
                        .evidenceLevel(ResponsivenessEvidenceLevel.HIGH_RELIABILITY)
                        .totalApplicationsObserved(20)
                        .respondedApplicationsCount(19)
                        .medianResponseDays(1.5)
                        .complianceRatePct(95.0)
                        .build())
                .compactBadgeType("COMMITMENT_HIGH")
                .build();

        when(responsivenessSignalService.resolveJobResponsivenessSignal(101L)).thenReturn(signalDto);

        publicMockMvc.perform(get("/api/v1/jobs/101/responsiveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.jobId").value(101))
                .andExpect(jsonPath("$.data.declaredCommitment.expectedDurationValue").value(3))
                .andExpect(jsonPath("$.data.declaredCommitment.scope").value("JOB"))
                .andExpect(jsonPath("$.data.historicalEvidence.evidenceLevel").value("HIGH_RELIABILITY"))
                .andExpect(jsonPath("$.data.historicalEvidence.medianResponseDays").value(1.5))
                .andExpect(jsonPath("$.data.compactBadgeType").value("COMMITMENT_HIGH"));
    }

    @Test
    @DisplayName("GET /api/v1/jobs/companies/{companyId}/responsiveness returns 200 with company signal")
    void getCompanyResponsiveness_returns200() throws Exception {
        JobResponsivenessSignalDto signalDto = JobResponsivenessSignalDto.builder()
                .companyId(500L)
                .hasDeclaredCommitment(false)
                .declaredCommitment(null)
                .hasHistoricalEvidence(false)
                .historicalEvidence(HistoricalResponsivenessEvidenceDto.builder()
                        .hasSufficientEvidence(false)
                        .evidenceLevel(ResponsivenessEvidenceLevel.INSUFFICIENT_DATA)
                        .totalApplicationsObserved(1)
                        .respondedApplicationsCount(0)
                        .build())
                .compactBadgeType("INSUFFICIENT_DATA")
                .build();

        when(responsivenessSignalService.resolveCompanyResponsivenessSignal(500L)).thenReturn(signalDto);

        publicMockMvc.perform(get("/api/v1/jobs/companies/500/responsiveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.companyId").value(500))
                .andExpect(jsonPath("$.data.hasDeclaredCommitment").value(false))
                .andExpect(jsonPath("$.data.historicalEvidence.evidenceLevel").value("INSUFFICIENT_DATA"));
    }

    @Test
    @DisplayName("POST /api/v1/recruiter/responsiveness/commitments returns 201 Created")
    void createCommitment_returns201() throws Exception {
        CreateCommitmentRequest request = CreateCommitmentRequest.builder()
                .companyId(500L)
                .jobId(101L)
                .scope(CommitmentScope.JOB)
                .expectedDurationValue(2)
                .expectedDurationUnit(CommitmentDurationUnit.BUSINESS_DAYS)
                .candidateExplanation("Quick response promise")
                .build();

        RecruiterResponseCommitmentDto createdDto = RecruiterResponseCommitmentDto.builder()
                .id(10L)
                .companyId(500L)
                .jobId(101L)
                .scope(CommitmentScope.JOB)
                .expectedDurationValue(2)
                .expectedDurationUnit(CommitmentDurationUnit.BUSINESS_DAYS)
                .status(CommitmentLifecycleStatus.ACTIVE)
                .candidateExplanation("Quick response promise")
                .build();

        when(commitmentService.createCommitment(any(CreateCommitmentRequest.class), any())).thenReturn(createdDto);

        recruiterMockMvc.perform(post("/api/v1/recruiter/responsiveness/commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(10))
                .andExpect(jsonPath("$.data.expectedDurationValue").value(2))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("GET /api/v1/recruiter/responsiveness/commitments/company/{companyId} returns 200 with list")
    void getCompanyCommitments_returns200() throws Exception {
        RecruiterResponseCommitmentDto dto = RecruiterResponseCommitmentDto.builder()
                .id(1L)
                .companyId(500L)
                .scope(CommitmentScope.COMPANY)
                .expectedDurationValue(5)
                .expectedDurationUnit(CommitmentDurationUnit.CALENDAR_DAYS)
                .status(CommitmentLifecycleStatus.ACTIVE)
                .build();

        when(commitmentService.getCommitmentsForCompany(eq(500L), any())).thenReturn(Collections.singletonList(dto));

        recruiterMockMvc.perform(get("/api/v1/recruiter/responsiveness/commitments/company/500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].scope").value("COMPANY"));
    }

    @Test
    @DisplayName("GET /api/v1/jobs/{jobId}/responsiveness/measurement returns 200 with detailed measurement")
    void getJobDetailedMeasurement_returns200() throws Exception {
        ResponsivenessMeasurementDetailDto measurement = ResponsivenessMeasurementDetailDto.builder()
                .jobId(101L)
                .companyId(500L)
                .totalApplicationsInWindow(15)
                .eligibleApplicationsCount(15)
                .respondedApplicationsCount(14)
                .unansweredApplicationsCount(1)
                .responseRatePct(93.3)
                .medianFirstResponseHours(36.0)
                .averageFirstResponseHours(40.0)
                .evidenceSufficiency(ResponsivenessEvidenceSufficiency.SUFFICIENT_EVIDENCE)
                .publicDisplayMode(PublicDisplayMode.FULL_DISPLAY)
                .methodologyExplanation("v1.0-module38")
                .build();

        when(responsivenessSignalService.getDetailedMeasurement(101L, null)).thenReturn(measurement);

        publicMockMvc.perform(get("/api/v1/jobs/101/responsiveness/measurement"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.jobId").value(101))
                .andExpect(jsonPath("$.data.totalApplicationsInWindow").value(15))
                .andExpect(jsonPath("$.data.unansweredApplicationsCount").value(1))
                .andExpect(jsonPath("$.data.responseRatePct").value(93.3))
                .andExpect(jsonPath("$.data.evidenceSufficiency").value("SUFFICIENT_EVIDENCE"))
                .andExpect(jsonPath("$.data.publicDisplayMode").value("FULL_DISPLAY"));
    }
}
