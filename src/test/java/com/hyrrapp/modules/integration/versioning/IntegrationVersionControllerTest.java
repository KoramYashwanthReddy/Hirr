package com.hyrrapp.modules.integration.versioning;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.environment.dto.RollbackConfigRequest;
import com.hyrrapp.modules.integration.versioning.controller.IntegrationVersionController;
import com.hyrrapp.modules.integration.versioning.dto.ChangeImpactAnalysisDto;
import com.hyrrapp.modules.integration.versioning.dto.CreateVersionRequest;
import com.hyrrapp.modules.integration.versioning.dto.VersionComparisonResultDto;
import com.hyrrapp.modules.integration.versioning.dto.VersionDetailDto;
import com.hyrrapp.modules.integration.versioning.service.IntegrationChangeImpactAnalysisService;
import com.hyrrapp.modules.integration.versioning.service.IntegrationVersionComparisonService;
import com.hyrrapp.modules.integration.versioning.service.IntegrationVersionManagementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IntegrationVersionControllerTest {

    @Mock
    private IntegrationVersionManagementService versionService;

    @Mock
    private IntegrationVersionComparisonService comparisonService;

    @Mock
    private IntegrationChangeImpactAnalysisService impactAnalysisService;

    @InjectMocks
    private IntegrationVersionController controller;

    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.COMPANY_OWNER)
                .build();
    }

    @Test
    @DisplayName("listVersions: Returns HTTP 200 and version history")
    void listVersions_returnsOk() {
        VersionDetailDto dto = VersionDetailDto.builder().id(101L).configVersion(1).build();
        when(versionService.getVersionHistory(principal, 10L, 50L)).thenReturn(List.of(dto));

        ResponseEntity<List<VersionDetailDto>> response = controller.listVersions(principal, 10L, 50L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(1);
    }

    @Test
    @DisplayName("createVersionRevision: Returns HTTP 201 and created version")
    void createVersionRevision_returnsCreated() {
        CreateVersionRequest req = CreateVersionRequest.builder().instanceId(50L).build();
        VersionDetailDto dto = VersionDetailDto.builder().id(102L).configVersion(2).build();
        when(versionService.createVersionRevision(principal, 10L, req)).thenReturn(dto);

        ResponseEntity<VersionDetailDto> response = controller.createVersionRevision(principal, 10L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().getConfigVersion()).isEqualTo(2);
    }

    @Test
    @DisplayName("compareVersions: Returns HTTP 200 and comparison result")
    void compareVersions_returnsOk() {
        VersionComparisonResultDto comp = VersionComparisonResultDto.builder().sourceVersion(1).targetVersion(2).build();
        when(comparisonService.compareVersions(principal, 101L, 102L)).thenReturn(comp);

        ResponseEntity<VersionComparisonResultDto> response = controller.compareVersions(principal, 10L, 101L, 102L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getSourceVersion()).isEqualTo(1);
    }

    @Test
    @DisplayName("analyzeImpact: Returns HTTP 200 and impact analysis")
    void analyzeImpact_returnsOk() {
        ChangeImpactAnalysisDto analysis = ChangeImpactAnalysisDto.builder().configId(101L).build();
        when(impactAnalysisService.analyzeImpact(principal, 10L, 101L)).thenReturn(analysis);

        ResponseEntity<ChangeImpactAnalysisDto> response = controller.analyzeImpact(principal, 10L, 101L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getConfigId()).isEqualTo(101L);
    }
}
