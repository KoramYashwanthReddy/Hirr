package com.hyrrapp.modules.integration.environment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.integration.adapter.core.AdapterConfigValidationResult;
import com.hyrrapp.modules.integration.adapter.core.IntegrationAdapter;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.dto.ConfigValidationResultDto;
import com.hyrrapp.modules.integration.environment.entity.IntegrationConfigValidationRecord;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.environment.repository.IntegrationConfigValidationRecordRepository;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigValidationEngine;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.vault.entity.IntegrationCredential;
import com.hyrrapp.modules.integration.vault.repository.IntegrationCredentialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IntegrationConfigValidationEngineTest {

    @Mock
    private IntegrationAdapterRegistry adapterRegistry;

    @Mock
    private IntegrationCredentialRepository credentialRepository;

    @Mock
    private IntegrationConfigValidationRecordRepository validationRecordRepository;

    @Mock
    private IntegrationAdapter adapter;

    private IntegrationConfigValidationEngine engine;
    private ObjectMapper objectMapper;

    private IntegrationEnvironment prodEnv;
    private IntegrationEnvironment devEnv;
    private IntegrationInstance slackInstance;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        engine = new IntegrationConfigValidationEngine(adapterRegistry, credentialRepository, validationRecordRepository, objectMapper);

        prodEnv = IntegrationEnvironment.builder()
                .id(1L)
                .envKey("production")
                .name("Production")
                .environmentType(EnvironmentType.PRODUCTION)
                .isProduction(true)
                .build();

        devEnv = IntegrationEnvironment.builder()
                .id(2L)
                .envKey("development")
                .name("Development")
                .environmentType(EnvironmentType.DEVELOPMENT)
                .isProduction(false)
                .build();

        slackInstance = IntegrationInstance.builder()
                .id(10L)
                .instanceKey("inst-slack-01")
                .name("Slack Workspace")
                .providerId("slack")
                .status(IntegrationLifecycleState.CONNECTED)
                .enabled(true)
                .build();
    }

    @Test
    @DisplayName("Validation: Valid HTTPS endpoint in production passes clean")
    void validate_validProductionConfig_passesClean() {
        IntegrationEnvironmentConfig config = IntegrationEnvironmentConfig.builder()
                .id(100L)
                .environmentId(1L)
                .instanceId(10L)
                .credentialReference("vault:slack:prod:main")
                .configData("{\"webhookUrl\":\"https://hooks.slack.com/services/T00/B00/X00\",\"channel\":\"#prod-alerts\"}")
                .build();

        when(adapterRegistry.getAdapter("slack")).thenReturn(Optional.of(adapter));
        when(adapter.validateConfiguration(anyMap())).thenReturn(AdapterConfigValidationResult.success(null));
        when(credentialRepository.findByInstanceId(10L)).thenReturn(Optional.of(new IntegrationCredential()));
        when(validationRecordRepository.save(any(IntegrationConfigValidationRecord.class))).thenAnswer(i -> i.getArgument(0));

        ConfigValidationResultDto result = engine.validate(prodEnv, slackInstance, config, "admin@hyrrapp.com");

        assertThat(result.getResult()).isEqualTo(ConfigValidationStatus.VALID);
        assertThat(result.getFindings()).isEmpty();
    }

    @Test
    @DisplayName("Validation: Insecure HTTP URL prohibited in Production")
    void validate_insecureHttpUrlInProduction_rejected() {
        IntegrationEnvironmentConfig config = IntegrationEnvironmentConfig.builder()
                .id(101L)
                .environmentId(1L)
                .instanceId(10L)
                .credentialReference("vault:slack:prod")
                .configData("{\"webhookUrl\":\"http://insecure-api.internal.com/callback\"}")
                .build();

        when(adapterRegistry.getAdapter("slack")).thenReturn(Optional.of(adapter));
        when(adapter.validateConfiguration(anyMap())).thenReturn(AdapterConfigValidationResult.success(null));
        when(credentialRepository.findByInstanceId(10L)).thenReturn(Optional.of(new IntegrationCredential()));
        when(validationRecordRepository.save(any(IntegrationConfigValidationRecord.class))).thenAnswer(i -> i.getArgument(0));

        ConfigValidationResultDto result = engine.validate(prodEnv, slackInstance, config, "admin@hyrrapp.com");

        assertThat(result.getResult()).isEqualTo(ConfigValidationStatus.INVALID);
        assertThat(result.getFindings()).anyMatch(f -> "INSECURE_HTTP_URL".equals(f.getRuleCode()));
    }

    @Test
    @DisplayName("Validation: Localhost addresses prohibited in Production")
    void validate_localhostInProduction_rejected() {
        IntegrationEnvironmentConfig config = IntegrationEnvironmentConfig.builder()
                .id(102L)
                .environmentId(1L)
                .instanceId(10L)
                .credentialReference("vault:slack:prod")
                .configData("{\"webhookUrl\":\"https://localhost:8080/callback\"}")
                .build();

        when(adapterRegistry.getAdapter("slack")).thenReturn(Optional.of(adapter));
        when(adapter.validateConfiguration(anyMap())).thenReturn(AdapterConfigValidationResult.success(null));
        when(credentialRepository.findByInstanceId(10L)).thenReturn(Optional.of(new IntegrationCredential()));
        when(validationRecordRepository.save(any(IntegrationConfigValidationRecord.class))).thenAnswer(i -> i.getArgument(0));

        ConfigValidationResultDto result = engine.validate(prodEnv, slackInstance, config, "admin@hyrrapp.com");

        assertThat(result.getResult()).isEqualTo(ConfigValidationStatus.INVALID);
        assertThat(result.getFindings()).anyMatch(f -> "LOCAL_HOST_PROHIBITED".equals(f.getRuleCode()));
    }

    @Test
    @DisplayName("Validation: Development credentials prohibited in Production (Cross-Env Leak)")
    void validate_devCredentialsInProduction_blocked() {
        IntegrationEnvironmentConfig config = IntegrationEnvironmentConfig.builder()
                .id(103L)
                .environmentId(1L)
                .instanceId(10L)
                .credentialReference("vault:slack:sandbox-test-key")
                .configData("{\"webhookUrl\":\"https://hooks.slack.com/services/prod\"}")
                .build();

        when(adapterRegistry.getAdapter("slack")).thenReturn(Optional.of(adapter));
        when(adapter.validateConfiguration(anyMap())).thenReturn(AdapterConfigValidationResult.success(null));
        when(credentialRepository.findByInstanceId(10L)).thenReturn(Optional.of(new IntegrationCredential()));
        when(validationRecordRepository.save(any(IntegrationConfigValidationRecord.class))).thenAnswer(i -> i.getArgument(0));

        ConfigValidationResultDto result = engine.validate(prodEnv, slackInstance, config, "admin@hyrrapp.com");

        assertThat(result.getResult()).isEqualTo(ConfigValidationStatus.BLOCKED);
        assertThat(result.getFindings()).anyMatch(f -> "CROSS_ENV_CREDENTIAL_LEAK".equals(f.getRuleCode()));
    }

    @Test
    @DisplayName("Validation: Production credentials prohibited in Development")
    void validate_prodCredentialsInDevelopment_blocked() {
        IntegrationEnvironmentConfig config = IntegrationEnvironmentConfig.builder()
                .id(104L)
                .environmentId(2L)
                .instanceId(10L)
                .credentialReference("vault:slack:production-master")
                .configData("{\"webhookUrl\":\"https://hooks.slack.com/services/dev\"}")
                .build();

        when(adapterRegistry.getAdapter("slack")).thenReturn(Optional.of(adapter));
        when(adapter.validateConfiguration(anyMap())).thenReturn(AdapterConfigValidationResult.success(null));
        when(credentialRepository.findByInstanceId(10L)).thenReturn(Optional.of(new IntegrationCredential()));
        when(validationRecordRepository.save(any(IntegrationConfigValidationRecord.class))).thenAnswer(i -> i.getArgument(0));

        ConfigValidationResultDto result = engine.validate(devEnv, slackInstance, config, "admin@hyrrapp.com");

        assertThat(result.getResult()).isEqualTo(ConfigValidationStatus.BLOCKED);
        assertThat(result.getFindings()).anyMatch(f -> "CROSS_ENV_CREDENTIAL_LEAK".equals(f.getRuleCode()));
    }

    @Test
    @DisplayName("Validation: Decommissioned instance blocked from activation")
    void validate_decommissionedInstance_blocked() {
        slackInstance.setStatus(IntegrationLifecycleState.DECOMMISSIONED);

        IntegrationEnvironmentConfig config = IntegrationEnvironmentConfig.builder()
                .id(105L)
                .environmentId(2L)
                .instanceId(10L)
                .credentialReference("vault:slack:dev")
                .configData("{\"webhookUrl\":\"https://hooks.slack.com/services/dev\"}")
                .build();

        when(adapterRegistry.getAdapter("slack")).thenReturn(Optional.of(adapter));
        when(adapter.validateConfiguration(anyMap())).thenReturn(AdapterConfigValidationResult.success(null));
        when(credentialRepository.findByInstanceId(10L)).thenReturn(Optional.of(new IntegrationCredential()));
        when(validationRecordRepository.save(any(IntegrationConfigValidationRecord.class))).thenAnswer(i -> i.getArgument(0));

        ConfigValidationResultDto result = engine.validate(devEnv, slackInstance, config, "admin@hyrrapp.com");

        assertThat(result.getResult()).isEqualTo(ConfigValidationStatus.BLOCKED);
        assertThat(result.getFindings()).anyMatch(f -> "INSTANCE_DECOMMISSIONED".equals(f.getRuleCode()));
    }
}
