package com.hyrrapp.modules.resumeintelligence.quota;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.quota.controller.ResumeParsingQuotaController;
import com.hyrrapp.modules.resumeintelligence.quota.dto.*;
import com.hyrrapp.modules.resumeintelligence.quota.enums.ParsingOperationType;
import com.hyrrapp.modules.resumeintelligence.quota.enums.ParsingQuotaStatus;
import com.hyrrapp.modules.resumeintelligence.quota.service.ResumeParsingQuotaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 17: Parsing Quota & Usage REST Controller Unit Tests")
class ResumeParsingQuotaControllerTest {

    @Mock
    private ResumeParsingQuotaService quotaService;

    private ResumeParsingQuotaController controller;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        controller = new ResumeParsingQuotaController(quotaService);

        User user = User.builder()
                .id(101L)
                .email("alex@example.com")
                .firstName("Alex")
                .lastName("Smith")
                .role(Role.USER)
                .build();
        principal = UserPrincipal.create(user);
    }

    @Test
    @DisplayName("GET /entitlement: Successfully retrieves parsing entitlement")
    void testGetEntitlement() {
        ResumeParsingEntitlementDto dto = ResumeParsingEntitlementDto.builder()
                .userId(101L)
                .planCode("FREE")
                .planName("FREE")
                .allocatedQuota(1)
                .unlimited(false)
                .build();

        when(quotaService.getEntitlement(principal)).thenReturn(dto);

        ResponseEntity<ApiResponse<ResumeParsingEntitlementDto>> response = controller.getEntitlement(principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getMonthlyLimit()).isEqualTo(1);
        assertThat(response.getBody().getData().getSubscriptionTier()).isEqualTo("FREE");

        verify(quotaService).getEntitlement(principal);
    }

    @Test
    @DisplayName("GET /usage: Successfully retrieves current usage summary")
    void testGetUsageSummary() {
        ResumeParsingUsageSummaryDto dto = ResumeParsingUsageSummaryDto.builder()
                .userId(101L)
                .planCode("STARTER")
                .planName("STARTER")
                .totalAllocatedQuota(10)
                .totalConsumed(3)
                .totalReserved(1)
                .remainingQuota(6)
                .build();

        when(quotaService.getUsageSummary(principal)).thenReturn(dto);

        ResponseEntity<ApiResponse<ResumeParsingUsageSummaryDto>> response = controller.getUsageSummary(principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getRemainingAvailable()).isEqualTo(6);
        assertThat(response.getBody().getData().getConsumedCount()).isEqualTo(3);

        verify(quotaService).getUsageSummary(principal);
    }

    @Test
    @DisplayName("GET /usage/history: Successfully retrieves paginated usage operations")
    void testGetUsageHistory() {
        ResumeParsingUsageOperationDto op = ResumeParsingUsageOperationDto.builder()
                .id(1L)
                .documentId(501L)
                .status(ParsingQuotaStatus.CONSUMED)
                .operationType(ParsingOperationType.STANDARD_PARSE)
                .quantity(1)
                .jobKey("job-123")
                .createdAt(LocalDateTime.now())
                .build();

        Pageable pageable = PageRequest.of(0, 10);
        Page<ResumeParsingUsageOperationDto> page = new PageImpl<>(List.of(op), pageable, 1);

        when(quotaService.getUsageHistory(eq(principal), any(Pageable.class))).thenReturn(page);

        ResponseEntity<ApiResponse<Page<ResumeParsingUsageOperationDto>>> response = controller.getUsageHistory(principal, pageable);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getTotalElements()).isEqualTo(1);
        assertThat(response.getBody().getData().getContent().get(0).getStatus()).isEqualTo(ParsingQuotaStatus.CONSUMED);

        verify(quotaService).getUsageHistory(eq(principal), any(Pageable.class));
    }

    @Test
    @DisplayName("GET /usage/{usageId}: Successfully retrieves single usage operation by ID")
    void testGetUsageOperation() {
        ResumeParsingUsageOperationDto op = ResumeParsingUsageOperationDto.builder()
                .id(99L)
                .documentId(501L)
                .status(ParsingQuotaStatus.RESERVED)
                .operationType(ParsingOperationType.STANDARD_PARSE)
                .quantity(1)
                .jobKey("job-99")
                .createdAt(LocalDateTime.now())
                .build();

        when(quotaService.getUsageOperationById(principal, 99L)).thenReturn(op);

        ResponseEntity<ApiResponse<ResumeParsingUsageOperationDto>> response = controller.getUsageOperation(principal, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getId()).isEqualTo(99L);
        assertThat(response.getBody().getData().getStatus()).isEqualTo(ParsingQuotaStatus.RESERVED);

        verify(quotaService).getUsageOperationById(principal, 99L);
    }

    @Test
    @DisplayName("POST /reserve: Successfully handles quota reservation request")
    void testReserveQuota() {
        ReserveQuotaRequest request = ReserveQuotaRequest.builder()
                .documentId(501L)
                .jobKey("job-uuid-501")
                .operationType(ParsingOperationType.STANDARD_PARSE)
                .quantity(1)
                .build();

        ReserveQuotaResponse res = ReserveQuotaResponse.builder()
                .reserved(true)
                .operationId(10L)
                .status(ParsingQuotaStatus.RESERVED)
                .remainingQuota(4)
                .message("Resume parsing quota reserved successfully")
                .build();

        when(quotaService.reserveQuota(principal, request)).thenReturn(res);

        ResponseEntity<ApiResponse<ReserveQuotaResponse>> response = controller.reserveQuota(principal, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().isReserved()).isTrue();
        assertThat(response.getBody().getData().getOperationId()).isEqualTo(10L);
        assertThat(response.getBody().getData().getRemainingQuota()).isEqualTo(4);

        verify(quotaService).reserveQuota(principal, request);
    }
}

