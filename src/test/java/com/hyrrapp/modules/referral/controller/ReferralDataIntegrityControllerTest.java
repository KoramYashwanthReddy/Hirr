package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.service.ReferralDataIntegrityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 09: Referral Data Integrity Controller Tests")
class ReferralDataIntegrityControllerTest {

    @Mock
    private ReferralDataIntegrityService dataIntegrityService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();

        ReferralDataIntegrityController controller = new ReferralDataIntegrityController(dataIntegrityService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/referrals/integrity/overview returns 200 with overview DTO")
    void shouldReturnIntegrityOverview() throws Exception {
        ReferralIntegrityOverviewDto overview = ReferralIntegrityOverviewDto.builder()
                .moduleId("MOD-09")
                .moduleName("Referral Data Integrity, Backward Compatibility & Migration Safety")
                .status("ACTIVE")
                .totalSubmissionsAudited(200L)
                .quarantinedRecordsCount(1L)
                .activeDatabaseConstraints(List.of("chk_ref_sub_not_self"))
                .temporalInvariants(List.of("submitted_at <= reviewed_at"))
                .businessUniquenessRules(List.of("Active referral uniqueness"))
                .migrationSafetyGuarantees(List.of("Non-destructive DDL"))
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(dataIntegrityService.getIntegrityOverview(any(), isNull())).thenReturn(overview);

        mockMvc.perform(get("/api/v1/referrals/integrity/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.moduleId").value("MOD-09"))
                .andExpect(jsonPath("$.data.totalSubmissionsAudited").value(200));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/integrity/audit-sweep runs audit sweep and returns 200")
    void shouldRunAuditSweep() throws Exception {
        ReferralIntegrityAuditResultDto auditResult = ReferralIntegrityAuditResultDto.builder()
                .auditRunId("RUN-INT-12345678")
                .companyId(101L)
                .valid(true)
                .totalRecordsAudited(50)
                .violationsFound(0)
                .autoRemediatedCount(0)
                .quarantinedCount(0)
                .verifiedInvariants(List.of("Temporal Sequence", "Referential Integrity"))
                .issuesFound(List.of())
                .violationsByType(Map.of())
                .auditTimestamp(LocalDateTime.now())
                .build();

        when(dataIntegrityService.runIntegrityAuditSweep(any(), eq(101L), eq(true))).thenReturn(auditResult);

        mockMvc.perform(post("/api/v1/referrals/integrity/audit-sweep")
                        .param("companyId", "101")
                        .param("autoRemediate", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.auditRunId").value("RUN-INT-12345678"))
                .andExpect(jsonPath("$.data.valid").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/integrity/quarantine returns paginated quarantined records")
    void shouldGetQuarantineRecords() throws Exception {
        ReferralQuarantineRecordDto record = ReferralQuarantineRecordDto.builder()
                .id(1L)
                .quarantineUuid("QRN-TEST-UUID")
                .entityType("REFERRAL_SUBMISSION")
                .recordId(101L)
                .companyId(5L)
                .defectCategory("TEMPORAL_SEQUENCE")
                .defectDescription("reviewed_at precedes submitted_at")
                .remediationStatus("UNRESOLVED")
                .quarantinedAt(LocalDateTime.now())
                .build();

        when(dataIntegrityService.getQuarantinedRecords(any(), eq(5L), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of(record), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/referrals/integrity/quarantine")
                        .param("companyId", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].quarantineUuid").value("QRN-TEST-UUID"))
                .andExpect(jsonPath("$.data.content[0].defectCategory").value("TEMPORAL_SEQUENCE"));
    }

    @Test
    @DisplayName("PUT /api/v1/referrals/integrity/quarantine/{uuid}/remediate remediates record")
    void shouldRemediateRecord() throws Exception {
        ReferralQuarantineRemediationRequest request = ReferralQuarantineRemediationRequest.builder()
                .remediationAction("MANUAL_REPAIRED")
                .remediationNotes("Corrected timestamps following candidate confirmation")
                .build();

        ReferralQuarantineRecordDto remediated = ReferralQuarantineRecordDto.builder()
                .id(1L)
                .quarantineUuid("QRN-TEST-UUID")
                .remediationStatus("REMEDIATED")
                .remediationAction("MANUAL_REPAIRED")
                .remediationNotes("Corrected timestamps following candidate confirmation")
                .build();

        when(dataIntegrityService.remediateQuarantinedRecord(any(), eq("QRN-TEST-UUID"), any(ReferralQuarantineRemediationRequest.class)))
                .thenReturn(remediated);

        mockMvc.perform(put("/api/v1/referrals/integrity/quarantine/QRN-TEST-UUID/remediate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.remediationStatus").value("REMEDIATED"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/integrity/quarantine/{uuid} returns 404 when not found")
    void shouldReturn404WhenQuarantineRecordNotFound() throws Exception {
        when(dataIntegrityService.getQuarantineRecordByUuid(any(), eq("QRN-NON-EXISTENT")))
                .thenThrow(new ReferralNotFoundException("REFERRAL_QUARANTINE_NOT_FOUND", "Quarantine record not found"));

        mockMvc.perform(get("/api/v1/referrals/integrity/quarantine/QRN-NON-EXISTENT"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REFERRAL_QUARANTINE_NOT_FOUND"));
    }
}

