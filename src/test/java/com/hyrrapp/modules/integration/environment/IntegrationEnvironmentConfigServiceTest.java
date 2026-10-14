package com.hyrrapp.modules.integration.environment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.dto.ConfigValidationResultDto;
import com.hyrrapp.modules.integration.environment.dto.CreateConfigRequest;
import com.hyrrapp.modules.integration.environment.dto.IntegrationEnvironmentConfigDto;
import com.hyrrapp.modules.integration.environment.dto.RollbackConfigRequest;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.ConfigLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigAuditService;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigValidationEngine;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentConfigService;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationOwnershipService;
import com.hyrrapp.modules.integration.vault.repository.IntegrationCredentialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationEnvironmentConfigServiceTest {

    @Mock private IntegrationEnvironmentConfigRepository configRepository;
    @Mock private IntegrationEnvironmentService environmentService;
    @Mock private IntegrationInstanceRepository instanceRepository;
    @Mock private IntegrationConfigValidationEngine validationEngine;
    @Mock private IntegrationCredentialRepository credentialRepository;
    @Mock private IntegrationConfigAuditService auditService;
    @Mock private IntegrationOwnershipService ownershipService;

    private IntegrationEnvironmentConfigService configService;
    private ObjectMapper objectMapper;

    private UserPrincipal principal;
    private IntegrationEnvironment devEnv;
    private IntegrationInstance instance;
    private IntegrationEnvironmentConfig draftConfig;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        configService = new IntegrationEnvironmentConfigService(
                configRepository, environmentService, instanceRepository,
                validationEngine, credentialRepository, auditService,
                ownershipService, objectMapper
        );

        principal = UserPrincipal.builder()
                .id(1L)
                .email("lead@company.com")
                .role(Role.COMPANY_OWNER)
                .build();

        devEnv = IntegrationEnvironment.builder()
                .id(1L)
                .envKey("development")
                .name("Development")
                .environmentType(EnvironmentType.DEVELOPMENT)
                .status(EnvironmentLifecycleStatus.ACTIVE)
                .scope(IntegrationScope.COMPANY)
                .companyId(10L)
                .build();

        instance = IntegrationInstance.builder()
                .id(50L)
                .instanceKey("inst-github-50")
                .name("GitHub Repositories")
                .providerId("github")
                .status(IntegrationLifecycleState.CONNECTED)
                .enabled(true)
                .build();

        draftConfig = IntegrationEnvironmentConfig.builder()
                .id(500L)
                .environmentId(1L)
                .instanceId(50L)
                .configStatus(ConfigLifecycleStatus.DRAFT)
                .validationStatus(ConfigValidationStatus.VALID)
                .configVersion(1)
                .configData("{\"org\":\"acme\",\"token\":\"ghp_secretTokenVal123\"}")
                .credentialReference("vault:gh:dev")
                .isActive(false)
                .version(0L)
                .build();
    }

    @Test
    @DisplayName("createDraftConfig: Successfully creates draft with incremented version")
    void createDraftConfig_success() {
        CreateConfigRequest request = CreateConfigRequest.builder()
                .instanceId(50L)
                .configData(Map.of("org", "acme", "autoSync", true))
                .credentialReference("vault:gh:dev")
                .build();

        when(environmentService.findAndAuthorize(principal, 1L)).thenReturn(devEnv);
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));
        when(configRepository.findMaxVersion(1L, 50L)).thenReturn(2);
        when(configRepository.save(any(IntegrationEnvironmentConfig.class))).thenAnswer(i -> {
            IntegrationEnvironmentConfig c = i.getArgument(0);
            c.setId(600L);
            return c;
        });

        IntegrationEnvironmentConfigDto dto = configService.createDraftConfig(principal, 1L, request);

        assertThat(dto).isNotNull();
        assertThat(dto.getConfigVersion()).isEqualTo(3);
        assertThat(dto.getConfigStatus()).isEqualTo(ConfigLifecycleStatus.DRAFT);
        verify(ownershipService).verifyAccess(eq(principal), eq(instance), eq(IntegrationCapability.CONFIGURE_INTEGRATION));
    }

    @Test
    @DisplayName("activateConfig: Deactivates previous active configuration atomically and activates new")
    void activateConfig_atomicallyDeactivatesPrevious() {
        IntegrationEnvironmentConfig currentActive = IntegrationEnvironmentConfig.builder()
                .id(499L)
                .environmentId(1L)
                .instanceId(50L)
                .configStatus(ConfigLifecycleStatus.ACTIVE)
                .validationStatus(ConfigValidationStatus.VALID)
                .configVersion(1)
                .isActive(true)
                .build();

        draftConfig.setConfigVersion(2);
        draftConfig.setValidationStatus(ConfigValidationStatus.VALID);

        when(environmentService.findAndAuthorize(principal, 1L)).thenReturn(devEnv);
        when(configRepository.findById(500L)).thenReturn(Optional.of(draftConfig));
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));
        when(configRepository.findByEnvironmentId(1L)).thenReturn(List.of(currentActive, draftConfig));
        when(configRepository.save(any(IntegrationEnvironmentConfig.class))).thenAnswer(i -> i.getArgument(0));

        IntegrationEnvironmentConfigDto activated = configService.activateConfig(principal, 1L, 500L);

        assertThat(activated.isActive()).isTrue();
        assertThat(activated.getConfigStatus()).isEqualTo(ConfigLifecycleStatus.ACTIVE);
        assertThat(currentActive.isActive()).isFalse();
        assertThat(currentActive.getConfigStatus()).isEqualTo(ConfigLifecycleStatus.DEACTIVATED);
    }

    @Test
    @DisplayName("activateConfig: Disallows activating configurations marked INVALID")
    void activateConfig_invalidConfigRejected() {
        draftConfig.setValidationStatus(ConfigValidationStatus.INVALID);

        when(environmentService.findAndAuthorize(principal, 1L)).thenReturn(devEnv);
        when(configRepository.findById(500L)).thenReturn(Optional.of(draftConfig));
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));

        assertThrows(BadRequestException.class, () ->
                configService.activateConfig(principal, 1L, 500L));
    }

    @Test
    @DisplayName("rollbackConfig: Restores settings from previous version into a new active version")
    void rollbackConfig_restoresSettings() {
        IntegrationEnvironmentConfig historicalV1 = IntegrationEnvironmentConfig.builder()
                .id(400L)
                .environmentId(1L)
                .instanceId(50L)
                .configVersion(1)
                .configData("{\"org\":\"acme-v1\",\"sync\":false}")
                .credentialReference("vault:gh:v1")
                .build();

        IntegrationEnvironmentConfig currentV2 = IntegrationEnvironmentConfig.builder()
                .id(500L)
                .environmentId(1L)
                .instanceId(50L)
                .configVersion(2)
                .isActive(true)
                .build();

        RollbackConfigRequest req = RollbackConfigRequest.builder()
                .targetVersion(1)
                .reason("Reverting broken v2 sync")
                .build();

        when(environmentService.findAndAuthorize(principal, 1L)).thenReturn(devEnv);
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));
        when(configRepository.findByEnvironmentIdAndInstanceIdAndConfigVersion(1L, 50L, 1)).thenReturn(Optional.of(historicalV1));
        when(configRepository.findMaxVersion(1L, 50L)).thenReturn(2);
        when(configRepository.findByEnvironmentIdAndInstanceIdAndIsActiveTrue(1L, 50L)).thenReturn(Optional.of(currentV2));
        when(configRepository.save(any(IntegrationEnvironmentConfig.class))).thenAnswer(i -> {
            IntegrationEnvironmentConfig c = i.getArgument(0);
            if (c.getId() == null) c.setId(700L);
            return c;
        });

        IntegrationEnvironmentConfigDto rolledBack = configService.rollbackConfig(principal, 1L, 50L, req);

        assertThat(rolledBack).isNotNull();
        assertThat(rolledBack.getConfigVersion()).isEqualTo(3);
        assertThat(rolledBack.isActive()).isTrue();
        assertThat(currentV2.isActive()).isFalse();
    }

    @Test
    @DisplayName("Security: Secret parameters in config are masked in DTOs and diffs")
    void sanitizeMap_redactsSecrets() {
        when(environmentService.findAndAuthorize(principal, 1L)).thenReturn(devEnv);
        when(configRepository.findById(500L)).thenReturn(Optional.of(draftConfig));
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));

        IntegrationEnvironmentConfigDto dto = configService.getConfigById(principal, 500L);

        assertThat(dto.getConfigData()).isNotNull();
        assertThat(dto.getConfigData().get("token")).isEqualTo("***REDACTED***");
        assertThat(dto.getConfigData().get("org")).isEqualTo("acme");
    }
}
