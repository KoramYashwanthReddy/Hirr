package com.hyrrapp.modules.integration.environment;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.environment.controller.IntegrationEnvironmentController;
import com.hyrrapp.modules.integration.environment.dto.*;
import com.hyrrapp.modules.integration.environment.model.EnvironmentLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigAuditService;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigComparisonService;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentHealthService;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationEnvironmentControllerTest {

    @Mock private IntegrationEnvironmentService environmentService;
    @Mock private IntegrationEnvironmentHealthService healthService;
    @Mock private IntegrationConfigComparisonService comparisonService;
    @Mock private IntegrationConfigAuditService auditService;

    @InjectMocks
    private IntegrationEnvironmentController controller;

    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/integrations/environments returns list")
    void listEnvironments_success() {
        IntegrationEnvironmentDto dto = IntegrationEnvironmentDto.builder()
                .id(1L)
                .envKey("development")
                .name("Development")
                .environmentType(EnvironmentType.DEVELOPMENT)
                .status(EnvironmentLifecycleStatus.ACTIVE)
                .build();

        when(environmentService.listEnvironments(principal)).thenReturn(List.of(dto));

        ApiResponse<List<IntegrationEnvironmentDto>> resp = controller.listEnvironments(principal);

        assertThat(resp.isSuccess()).isTrue();
        assertThat(resp.getData()).hasSize(1);
        assertThat(resp.getData().get(0).getEnvKey()).isEqualTo("development");
    }

    @Test
    @DisplayName("POST /api/v1/integrations/environments creates environment")
    void createEnvironment_success() {
        CreateEnvironmentRequest req = CreateEnvironmentRequest.builder()
                .envKey("staging-qa")
                .name("Staging QA")
                .environmentType(EnvironmentType.STAGING)
                .build();

        IntegrationEnvironmentDto created = IntegrationEnvironmentDto.builder()
                .id(5L)
                .envKey("staging-qa")
                .name("Staging QA")
                .build();

        when(environmentService.createEnvironment(principal, req)).thenReturn(created);

        ApiResponse<IntegrationEnvironmentDto> resp = controller.createEnvironment(principal, req);

        assertThat(resp.isSuccess()).isTrue();
        assertThat(resp.getData().getId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("GET /health returns environment health summary")
    void healthSummary_success() {
        EnvironmentHealthSummaryDto summary = EnvironmentHealthSummaryDto.builder()
                .totalEnvironments(4)
                .activeEnvironments(4)
                .activeConfigs(2)
                .validConfigs(2)
                .build();

        when(healthService.getHealthSummary(principal)).thenReturn(summary);

        ApiResponse<EnvironmentHealthSummaryDto> resp = controller.getHealthSummary(principal);

        assertThat(resp.isSuccess()).isTrue();
        assertThat(resp.getData().getTotalEnvironments()).isEqualTo(4);
    }

    @Test
    @DisplayName("GET /compare returns cross-environment comparison")
    void compareEnvironments_success() {
        EnvironmentComparisonDto comp = EnvironmentComparisonDto.builder()
                .sourceEnvId(1L)
                .targetEnvId(2L)
                .sourceEnvName("Development")
                .targetEnvName("Production")
                .build();

        when(comparisonService.compareEnvironments(principal, 1L, 2L, null)).thenReturn(comp);

        ApiResponse<EnvironmentComparisonDto> resp = controller.compareEnvironments(principal, 1L, 2L, null);

        assertThat(resp.isSuccess()).isTrue();
        assertThat(resp.getData().getSourceEnvName()).isEqualTo("Development");
    }

    @Test
    @DisplayName("Unauthenticated request throws AccessDeniedException")
    void unauthenticatedRequest_rejected() {
        assertThrows(AccessDeniedException.class, () ->
                controller.listEnvironments(null));
    }
}
