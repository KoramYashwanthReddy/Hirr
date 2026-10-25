package com.hyrrapp.common.contract.api;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.ErrorResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.identity.TenantContextDto;
import com.hyrrapp.common.contract.identity.UserPrincipalDto;
import com.hyrrapp.common.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 06: API Response, Error Contract, and Context DTO Tests")
class ApiContractAndErrorResponseTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("API-1: ApiResponse<T> correctly wraps data and serializes timestamp and success flag")
    void testApiResponseSerialization() throws Exception {
        TenantContextDto context = TenantContextDto.builder()
                .tenantId(202L)
                .companyId(202L)
                .callerService("hyrrapp-gateway")
                .roles(List.of("ROLE_RECRUITER"))
                .build();

        ApiResponse<TenantContextDto> response = ApiResponse.success("Tenant resolved", context);

        String json = objectMapper.writeValueAsString(response);
        assertThat(json).contains("\"success\":true");
        assertThat(json).contains("\"code\":\"SUCCESS\"");
        assertThat(json).contains("\"callerService\":\"hyrrapp-gateway\"");

        ApiResponse<TenantContextDto> deserialized = objectMapper.readValue(
                json, new TypeReference<ApiResponse<TenantContextDto>>() {});

        assertThat(deserialized.isSuccess()).isTrue();
        assertThat(deserialized.getData().getTenantId()).isEqualTo(202L);
    }

    @Test
    @DisplayName("API-2: ErrorResponse captures machine-readable codes, HTTP status, and field errors")
    void testErrorResponseSerialization() throws Exception {
        ErrorResponse errorResponse = ErrorResponse.builder()
                .success(false)
                .status(400)
                .error("Bad Request")
                .code(ErrorCode.VALIDATION_ERROR.name())
                .message("One or more fields failed validation")
                .path("/api/v1/jobs/102/apply")
                .correlationId("corr-9988-7766")
                .requestId("req-12345")
                .fieldErrors(Map.of(
                        "years_experience", "Must be greater than 0",
                        "resumeDocumentId", "Resume document is required"
                ))
                .timestamp(LocalDateTime.parse("2026-10-24T12:00:00"))
                .build();

        String json = objectMapper.writeValueAsString(errorResponse);
        assertThat(json).contains("\"status\":400");
        assertThat(json).contains("\"code\":\"VALIDATION_ERROR\"");
        assertThat(json).contains("\"years_experience\":\"Must be greater than 0\"");
        assertThat(json).contains("\"correlationId\":\"corr-9988-7766\"");

        ErrorResponse deserialized = objectMapper.readValue(json, ErrorResponse.class);
        assertThat(deserialized.getStatus()).isEqualTo(400);
        assertThat(deserialized.getFieldErrors()).hasSize(2);
        assertThat(deserialized.getCorrelationId()).isEqualTo("corr-9988-7766");
    }

    @Test
    @DisplayName("API-3: PageResponse<T> serializes pagination metadata accurately")
    void testPageResponseSerialization() throws Exception {
        PageResponse<String> pageResponse = PageResponse.<String>builder()
                .content(List.of("Engineering", "Product", "Design"))
                .page(0)
                .size(10)
                .totalElements(3L)
                .totalPages(1)
                .first(true)
                .last(true)
                .build();

        String json = objectMapper.writeValueAsString(pageResponse);
        assertThat(json).contains("\"totalElements\":3");
        assertThat(json).contains("\"size\":10");

        PageResponse<String> deserialized = objectMapper.readValue(
                json, new TypeReference<PageResponse<String>>() {});

        assertThat(deserialized.getContent()).hasSize(3);
        assertThat(deserialized.getTotalPages()).isEqualTo(1);
    }

    @Test
    @DisplayName("API-4: UserPrincipalDto serializes cross-service identity permissions cleanly")
    void testUserPrincipalDtoSerialization() throws Exception {
        UserPrincipalDto principal = UserPrincipalDto.builder()
                .userId(1001L)
                .email("recruiter@acme.com")
                .roles(List.of("ROLE_RECRUITER"))
                .permissions(List.of("job:create", "job:publish", "application:read"))
                .build();

        String json = objectMapper.writeValueAsString(principal);
        UserPrincipalDto deserialized = objectMapper.readValue(json, UserPrincipalDto.class);

        assertThat(deserialized.getUserId()).isEqualTo(1001L);
        assertThat(deserialized.getPermissions()).contains("job:publish");
    }
}
