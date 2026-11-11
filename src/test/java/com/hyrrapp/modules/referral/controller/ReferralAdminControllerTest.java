package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralComponentStatus;
import com.hyrrapp.modules.referral.model.ReferralFindingSeverity;
import com.hyrrapp.modules.referral.model.ReferralFindingStatus;
import com.hyrrapp.modules.referral.model.ReferralIntegrationCategory;
import com.hyrrapp.modules.referral.service.ReferralReadinessService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReferralAdminControllerTest {

    @Mock
    private ReferralReadinessService readinessService;

    @InjectMocks
    private ReferralAdminController controller;

    @Test
    @DisplayName("Should return 200 OK with readiness summary")
    void shouldReturnReadinessSummary() {
        ReferralReadinessSummaryDto mockSummary = ReferralReadinessSummaryDto.builder()
                .overallStatus("ACTION_REQUIRED")
                .totalComponents(14)
                .verifiedExistingCount(10)
                .totalModules(89)
                .completedModules(1)
                .readyModules(2)
                .build();

        when(readinessService.getReadinessSummary()).thenReturn(mockSummary);

        ResponseEntity<ApiResponse<ReferralReadinessSummaryDto>> response = controller.getReadinessSummary();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getTotalModules()).isEqualTo(89);
    }

    @Test
    @DisplayName("Should return 200 OK with component inventory")
    void shouldReturnComponentInventory() {
        ReferralIntegrationComponentDto comp = ReferralIntegrationComponentDto.builder()
                .id("REF-INT-01")
                .name("IAM & Security")
                .status(ReferralComponentStatus.VERIFIED_EXISTING)
                .build();

        when(readinessService.getComponentInventory()).thenReturn(List.of(comp));

        ResponseEntity<ApiResponse<List<ReferralIntegrationComponentDto>>> response = controller.getComponentInventory();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData()).hasSize(1);
        assertThat(response.getBody().getData().get(0).getId()).isEqualTo("REF-INT-01");
    }

    @Test
    @DisplayName("Should return 404 when component not found")
    void shouldReturn404WhenComponentNotFound() {
        when(readinessService.getComponentById("UNKNOWN")).thenReturn(null);

        ResponseEntity<ApiResponse<ReferralIntegrationComponentDto>> response = controller.getComponentById("UNKNOWN");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().isSuccess()).isFalse();
    }

    @Test
    @DisplayName("Should return 200 OK with 89-module roadmap")
    void shouldReturnModuleRoadmap() {
        ReferralModuleRoadmapDto mod = ReferralModuleRoadmapDto.builder()
                .moduleNumber(1)
                .moduleCode("MOD-01")
                .moduleName("Enterprise Referral Architecture")
                .build();

        when(readinessService.getModuleRoadmap()).thenReturn(List.of(mod));

        ResponseEntity<ApiResponse<List<ReferralModuleRoadmapDto>>> response = controller.getModuleRoadmap();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Should return 200 OK with diagnostics")
    void shouldReturnDiagnostics() {
        ReferralArchitectureDiagnosticDto diag = ReferralArchitectureDiagnosticDto.builder()
                .databaseConnectionStatus("OPERATIONAL")
                .springSecurityStatus("AUTHENTICATED_STATELESS_RBAC")
                .build();

        when(readinessService.getDiagnostics()).thenReturn(diag);

        ResponseEntity<ApiResponse<ReferralArchitectureDiagnosticDto>> response = controller.getDiagnostics();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getDatabaseConnectionStatus()).isEqualTo("OPERATIONAL");
    }

    @Test
    @DisplayName("Should trigger readiness sweep and return result")
    void shouldTriggerReadinessSweep() {
        ReferralReadinessVerificationResultDto result = ReferralReadinessVerificationResultDto.builder()
                .status("COMPLETED")
                .checkedComponents(14)
                .verifiedComponents(10)
                .readyForModule02(true)
                .build();

        when(readinessService.verifyArchitectureReadiness()).thenReturn(result);

        ResponseEntity<ApiResponse<ReferralReadinessVerificationResultDto>> response = controller.verifyArchitectureReadiness();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().isReadyForModule02()).isTrue();
    }

    @Test
    @DisplayName("Should return 201 Created when audit finding is created")
    void shouldCreateAuditFinding() {
        CreateReferralFindingRequest req = CreateReferralFindingRequest.builder()
                .findingCode("REF-TEST-01")
                .title("Test Finding")
                .category(ReferralIntegrationCategory.COMPANY_AND_TENANCY)
                .severity(ReferralFindingSeverity.HIGH)
                .affectedComponent("Comp")
                .description("Desc")
                .build();

        ReferralAuditFindingDto createdDto = ReferralAuditFindingDto.builder()
                .id(1L)
                .findingCode("REF-TEST-01")
                .title("Test Finding")
                .status(ReferralFindingStatus.OPEN)
                .createdAt(LocalDateTime.now())
                .build();

        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn("SUPER_ADMIN");
        when(readinessService.createFinding(eq(req), anyString())).thenReturn(createdDto);

        ResponseEntity<ApiResponse<ReferralAuditFindingDto>> response = controller.createFinding(req, auth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().getData().getFindingCode()).isEqualTo("REF-TEST-01");
    }

    @Test
    @DisplayName("Should return 409 Conflict when duplicate finding code is submitted")
    void shouldReturn409OnDuplicateFindingCode() {
        CreateReferralFindingRequest req = CreateReferralFindingRequest.builder()
                .findingCode("REF-DUPLICATE")
                .title("Test Finding")
                .category(ReferralIntegrationCategory.COMPANY_AND_TENANCY)
                .severity(ReferralFindingSeverity.HIGH)
                .affectedComponent("Comp")
                .description("Desc")
                .build();

        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn("SUPER_ADMIN");
        when(readinessService.createFinding(eq(req), anyString()))
                .thenThrow(new IllegalArgumentException("Finding code already exists"));

        ResponseEntity<ApiResponse<ReferralAuditFindingDto>> response = controller.createFinding(req, auth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().isSuccess()).isFalse();
    }
}

