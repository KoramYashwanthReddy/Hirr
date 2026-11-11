package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.service.ReferralApiMetadataService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 04: Referral API Controller Unit & MockMvc Tests")
class ReferralApiControllerTest {

    @Mock
    private ReferralApiMetadataService apiMetadataService;

    @InjectMocks
    private ReferralApiController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("Should return 200 OK with API overview telemetry")
    void shouldReturnApiOverview() {
        ReferralApiOverviewDto mockOverview = ReferralApiOverviewDto.builder()
                .architectureStatus("OPERATIONAL")
                .totalEndpoints(27)
                .totalErrorCodes(15)
                .supportedVersions(List.of("v1"))
                .correlationHeader("X-Request-ID")
                .altCorrelationHeader("X-Correlation-ID")
                .correlationTracingActive(true)
                .auditTimestamp(LocalDateTime.now())
                .build();

        when(apiMetadataService.getApiOverview()).thenReturn(mockOverview);

        ResponseEntity<ApiResponse<ReferralApiOverviewDto>> response = controller.getApiOverview();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getTotalEndpoints()).isEqualTo(27);
        assertThat(response.getBody().getData().getTotalErrorCodes()).isEqualTo(15);
    }

    @Test
    @DisplayName("Should return 200 OK with endpoint contracts via MockMvc")
    void shouldReturnEndpointContractsViaMockMvc() throws Exception {
        ReferralEndpointContractDto contract = ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/api/endpoints")
                .method("GET")
                .summary("Endpoint Contracts Registry")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .moduleCode("MOD-04")
                .statusCodes(List.of(200, 401, 403))
                .build();

        when(apiMetadataService.getEndpointContracts()).thenReturn(List.of(contract));

        mockMvc.perform(get("/api/v1/referrals/api/endpoints")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].path").value("/api/v1/referrals/api/endpoints"))
                .andExpect(jsonPath("$.data[0].moduleCode").value("MOD-04"));
    }

    @Test
    @DisplayName("Should return 200 OK with error code catalogue via MockMvc")
    void shouldReturnErrorCodeCatalogueViaMockMvc() throws Exception {
        ReferralErrorCodeDto errorDto = ReferralErrorCodeDto.builder()
                .code("REFERRAL_VALIDATION_FAILED")
                .httpStatus(400)
                .statusName("Bad Request")
                .category("VALIDATION")
                .description("Validation failed")
                .remediationAdvice("Check fields")
                .build();

        when(apiMetadataService.getErrorCodeCatalog()).thenReturn(List.of(errorDto));

        mockMvc.perform(get("/api/v1/referrals/api/errors")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].code").value("REFERRAL_VALIDATION_FAILED"))
                .andExpect(jsonPath("$.data[0].httpStatus").value(400));
    }

    @Test
    @DisplayName("Should return 200 OK when validating a compliant payload")
    void shouldValidateCompliantPayload() throws Exception {
        ReferralPayloadValidationRequest req = ReferralPayloadValidationRequest.builder()
                .referrerUserId("usr_123")
                .candidateEmail("test@example.com")
                .jobId("job_456")
                .candidateName("Jane Doe")
                .attributionChannel("EMPLOYEE")
                .build();

        ReferralPayloadValidationResultDto resultDto = ReferralPayloadValidationResultDto.builder()
                .valid(true)
                .evaluatedFieldCount(5)
                .validationOutcome("PASSED_ALL_CONSTRAINTS")
                .candidateEmail("test@example.com")
                .attributionChannel("EMPLOYEE")
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(apiMetadataService.validateSamplePayload(any())).thenReturn(resultDto);

        mockMvc.perform(post("/api/v1/referrals/api/validate-payload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.valid").value(true));
    }

    @Test
    @DisplayName("Should return 400 with standardized ErrorResponse when payload fails Bean Validation")
    void shouldReturn400WhenPayloadFailsValidation() throws Exception {
        // Invalid request: missing candidateEmail, candidateName too short, invalid channel
        ReferralPayloadValidationRequest invalidReq = ReferralPayloadValidationRequest.builder()
                .referrerUserId("usr_123")
                .candidateEmail("not-an-email")
                .jobId("")
                .candidateName("A") // min 2
                .attributionChannel("INVALID_CHANNEL")
                .build();

        mockMvc.perform(post("/api/v1/referrals/api/validate-payload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors").isMap());
    }

    @Test
    @DisplayName("Should trigger simulate-error and return normalized 404 ErrorResponse")
    void shouldSimulateNotFoundException() throws Exception {
        ReferralErrorSimulationRequest req = ReferralErrorSimulationRequest.builder()
                .errorType("NOT_FOUND")
                .customMessage("Simulated referral campaign missing")
                .build();

        doThrow(new ReferralNotFoundException("REFERRAL_RESOURCE_NOT_FOUND", "Simulated referral campaign missing"))
                .when(apiMetadataService).simulateError(any());

        mockMvc.perform(post("/api/v1/referrals/api/simulate-error")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("REFERRAL_RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Simulated referral campaign missing"));
    }
}

