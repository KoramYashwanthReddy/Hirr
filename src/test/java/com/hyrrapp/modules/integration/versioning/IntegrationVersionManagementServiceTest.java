package com.hyrrapp.modules.integration.versioning;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.dto.RollbackConfigRequest;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.ConfigLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigAuditService;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigValidationEngine;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.versioning.dto.CreateVersionRequest;
import com.hyrrapp.modules.integration.versioning.dto.VersionDetailDto;
import com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus;
import com.hyrrapp.modules.integration.versioning.model.ChangeClassification;
import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import com.hyrrapp.modules.integration.versioning.service.IntegrationChangeApprovalService;
import com.hyrrapp.modules.integration.versioning.service.IntegrationRiskAssessmentService;
import com.hyrrapp.modules.integration.versioning.service.IntegrationVersionComparisonService;
import com.hyrrapp.modules.integration.versioning.service.IntegrationVersionManagementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationVersionManagementServiceTest {

    @Mock
    private IntegrationEnvironmentService environmentService;

    @Mock
    private IntegrationEnvironmentConfigRepository configRepository;

    @Mock
    private IntegrationInstanceRepository instanceRepository;

    @Mock
    private IntegrationConfigValidationEngine validationEngine;

    @Mock
    private IntegrationConfigAuditService auditService;

    @Mock
    private IntegrationVersionComparisonService comparisonService;

    @Mock
    private IntegrationRiskAssessmentService riskAssessmentService;

    @Mock
    private IntegrationChangeApprovalService approvalService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private IntegrationVersionManagementService versionService;

    private UserPrincipal principal;
    private IntegrationEnvironment prodEnv;
    private IntegrationInstance instance;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.COMPANY_OWNER)
                .build();

        prodEnv = IntegrationEnvironment.builder()
                .id(20L)
                .envKey("production")
                .name("Production")
                .environmentType(EnvironmentType.PRODUCTION)
                .isProduction(true)
                .build();

        instance = IntegrationInstance.builder()
                .id(50L)
                .name("Primary Jira")
                .providerId("jira")
                .build();
    }

    @Test
    @DisplayName("createVersionRevision: Increments version number, computes checksum, and persists draft revision")
    void createVersionRevision_incrementsVersionAndComputesChecksum() {
        when(environmentService.findAndAuthorize(principal, 20L)).thenReturn(prodEnv);
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));
        when(configRepository.findMaxVersion(20L, 50L)).thenReturn(3);
        when(approvalService.calculateChecksum(any(), any())).thenReturn("mock-sha256-checksum");

        when(riskAssessmentService.assessRisk(any(), any(), any(), any(), any(), eq(true)))
                .thenReturn(new IntegrationRiskAssessmentService.AssessmentResult(
                        ChangeClassification.CONFIGURATION_CHANGE,
                        ChangeRiskLevel.HIGH,
                        List.of("Production tier change"),
                        true
                ));

        when(configRepository.save(any(IntegrationEnvironmentConfig.class)))
                .thenAnswer(i -> {
                    IntegrationEnvironmentConfig c = i.getArgument(0);
                    c.setId(301L);
                    return c;
                });

        CreateVersionRequest req = CreateVersionRequest.builder()
                .instanceId(50L)
                .configData(Map.of("project_key", "HIRR", "timeout", 45))
                .credentialReference("vault:jira:prod")
                .changeSummary("Add project key")
                .build();

        VersionDetailDto dto = versionService.createVersionRevision(principal, 20L, req);

        assertThat(dto.getConfigVersion()).isEqualTo(4);
        assertThat(dto.getConfigChecksum()).isEqualTo("mock-sha256-checksum");
        assertThat(dto.getRiskLevel()).isEqualTo(ChangeRiskLevel.HIGH);
        assertThat(dto.getApprovalStatus()).isEqualTo(ChangeApprovalStatus.DRAFT);
        assertThat(dto.isRequiresApproval()).isTrue();

        verify(auditService).recordAudit(eq(principal), any(), eq(20L), eq(50L), eq(301L), isNull(), anyString(), eq("SUCCESS"));
    }

    @Test
    @DisplayName("activateVersion: Blocks activation in production when approvalStatus is not APPROVED")
    void activateVersion_blockedWhenUnapprovedInProduction() {
        IntegrationEnvironmentConfig unapprovedConfig = IntegrationEnvironmentConfig.builder()
                .id(301L)
                .environmentId(20L)
                .instanceId(50L)
                .configVersion(4)
                .riskLevel(ChangeRiskLevel.HIGH)
                .approvalStatus(ChangeApprovalStatus.PENDING_REVIEW)
                .validationStatus(ConfigValidationStatus.VALID)
                .build();

        when(environmentService.findAndAuthorize(principal, 20L)).thenReturn(prodEnv);
        when(configRepository.findById(301L)).thenReturn(Optional.of(unapprovedConfig));
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));

        assertThrows(BadRequestException.class, () ->
                versionService.activateVersion(principal, 20L, 301L));
    }

    @Test
    @DisplayName("activateVersion: Atomically activates approved version and deactivates prior active version")
    void activateVersion_activatesApprovedVersion() {
        IntegrationEnvironmentConfig approvedConfig = IntegrationEnvironmentConfig.builder()
                .id(301L)
                .environmentId(20L)
                .instanceId(50L)
                .configVersion(4)
                .riskLevel(ChangeRiskLevel.HIGH)
                .approvalStatus(ChangeApprovalStatus.APPROVED)
                .validationStatus(ConfigValidationStatus.VALID)
                .lastValidatedAt(LocalDateTime.now())
                .isActive(false)
                .build();

        IntegrationEnvironmentConfig priorActive = IntegrationEnvironmentConfig.builder()
                .id(300L)
                .environmentId(20L)
                .instanceId(50L)
                .configVersion(3)
                .isActive(true)
                .configStatus(ConfigLifecycleStatus.ACTIVE)
                .build();

        when(environmentService.findAndAuthorize(principal, 20L)).thenReturn(prodEnv);
        when(configRepository.findById(301L)).thenReturn(Optional.of(approvedConfig));
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));
        when(configRepository.findByEnvironmentIdAndInstanceIdAndIsActiveTrue(20L, 50L))
                .thenReturn(Optional.of(priorActive));
        when(configRepository.save(any(IntegrationEnvironmentConfig.class))).thenAnswer(i -> i.getArgument(0));

        VersionDetailDto dto = versionService.activateVersion(principal, 20L, 301L);

        assertThat(dto.isActive()).isTrue();
        assertThat(approvedConfig.getConfigStatus()).isEqualTo(ConfigLifecycleStatus.ACTIVE);
        assertThat(priorActive.isActive()).isFalse();
        assertThat(priorActive.getConfigStatus()).isEqualTo(ConfigLifecycleStatus.DEACTIVATED);

        verify(auditService, atLeastOnce()).recordAudit(eq(principal), any(), eq(20L), eq(50L), any(), isNull(), anyString(), eq("SUCCESS"));
    }

    @Test
    @DisplayName("rollbackVersion: Restores target version settings as a newly incremented active revision")
    void rollbackVersion_restoresHistoricalVersion() {
        IntegrationEnvironmentConfig targetOldV2 = IntegrationEnvironmentConfig.builder()
                .id(200L)
                .environmentId(20L)
                .instanceId(50L)
                .configVersion(2)
                .configData("{\"target\":\"v2-settings\"}")
                .credentialReference("vault:jira:v2")
                .build();

        when(environmentService.findAndAuthorize(principal, 20L)).thenReturn(prodEnv);
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));
        when(configRepository.findByEnvironmentIdAndInstanceIdAndConfigVersion(20L, 50L, 2))
                .thenReturn(Optional.of(targetOldV2));
        when(configRepository.findMaxVersion(20L, 50L)).thenReturn(4);
        when(approvalService.calculateChecksum(any(), any())).thenReturn("rollback-checksum");
        when(configRepository.save(any(IntegrationEnvironmentConfig.class))).thenAnswer(i -> i.getArgument(0));

        RollbackConfigRequest req = RollbackConfigRequest.builder()
                .targetVersion(2)
                .reason("Critical regression observed in v4")
                .build();

        VersionDetailDto dto = versionService.rollbackVersion(principal, 20L, 50L, req);

        assertThat(dto.getConfigVersion()).isEqualTo(5);
        assertThat(dto.isActive()).isTrue();
        assertThat(dto.getParentConfigId()).isEqualTo(200L);
        assertThat(dto.getChangeSummary()).contains("Rollback to version 2");

        verify(auditService).recordAudit(eq(principal), any(), eq(20L), eq(50L), any(), isNull(), anyString(), eq("SUCCESS"));
    }
}
