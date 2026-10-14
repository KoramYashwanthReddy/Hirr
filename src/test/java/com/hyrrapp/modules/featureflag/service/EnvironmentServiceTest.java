package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.Environment;
import com.hyrrapp.modules.featureflag.entity.EnvironmentStatus;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagEnvironmentConfig;
import com.hyrrapp.modules.featureflag.repository.EnvironmentRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagEnvironmentConfigRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.service.impl.EnvironmentServiceImpl;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EnvironmentServiceTest {

    @Mock
    private EnvironmentRepository environmentRepository;

    @Mock
    private FeatureFlagRepository featureFlagRepository;

    @Mock
    private FeatureFlagEnvironmentConfigRepository configRepository;

    @Mock
    private RuntimeEnvironmentResolver runtimeEnvironmentResolver;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @InjectMocks
    private EnvironmentServiceImpl environmentService;

    private Environment sampleEnv;
    private FeatureFlag sampleFlag;

    @BeforeEach
    void setUp() {
        sampleEnv = Environment.builder()
                .id(1L)
                .name("Staging")
                .key("staging")
                .description("Staging test environment")
                .status(EnvironmentStatus.ACTIVE)
                .isDefault(false)
                .version(0L)
                .build();

        sampleFlag = FeatureFlag.builder()
                .id(10L)
                .name("AI Resume Parser")
                .flagKey("AI_RESUME_PARSER")
                .category("AI & Automation")
                .enabled(true)
                .build();
    }

    @Test
    @DisplayName("createEnvironment successfully saves environment and initializes flags to disabled (safe default)")
    void createEnvironment_Success() {
        CreateEnvironmentRequest request = CreateEnvironmentRequest.builder()
                .name("Staging")
                .key("staging")
                .description("Staging test environment")
                .isDefault(false)
                .build();

        when(environmentRepository.existsByKey("staging")).thenReturn(false);
        when(environmentRepository.save(any(Environment.class))).thenReturn(sampleEnv);
        when(featureFlagRepository.findAll()).thenReturn(List.of(sampleFlag));

        EnvironmentResponse response = environmentService.createEnvironment(request, 1L, "superadmin@hyrrapp.com");

        assertThat(response).isNotNull();
        assertThat(response.getKey()).isEqualTo("staging");
        verify(configRepository, times(1)).save(argThat(cfg ->
                !cfg.isEnabled() && cfg.getFeatureFlag().equals(sampleFlag)
        ));
        verify(auditLogService).logAction(eq(1L), eq("superadmin@hyrrapp.com"), eq(1L), eq("staging"), eq("ENVIRONMENT_CREATED"), anyString());
    }

    @Test
    @DisplayName("createEnvironment throws DuplicateResourceException on duplicate key")
    void createEnvironment_DuplicateKey_ThrowsException() {
        CreateEnvironmentRequest request = CreateEnvironmentRequest.builder()
                .name("Staging")
                .key("staging")
                .build();

        when(environmentRepository.existsByKey("staging")).thenReturn(true);

        assertThatThrownBy(() -> environmentService.createEnvironment(request, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(DuplicateResourceException.class);
        verify(environmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("getEnvironmentById returns matching response")
    void getEnvironmentById_Success() {
        when(environmentRepository.findById(1L)).thenReturn(Optional.of(sampleEnv));

        EnvironmentResponse response = environmentService.getEnvironmentById(1L);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getKey()).isEqualTo("staging");
    }

    @Test
    @DisplayName("getEnvironmentById throws ResourceNotFoundException when missing")
    void getEnvironmentById_NotFound_ThrowsException() {
        when(environmentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> environmentService.getEnvironmentById(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("updateEnvironment updates name, description and logs audit")
    void updateEnvironment_Success() {
        when(environmentRepository.findById(1L)).thenReturn(Optional.of(sampleEnv));
        when(environmentRepository.save(any(Environment.class))).thenAnswer(i -> i.getArgument(0));

        UpdateEnvironmentRequest request = UpdateEnvironmentRequest.builder()
                .name("Staging Updated")
                .description("Updated staging description")
                .build();

        EnvironmentResponse response = environmentService.updateEnvironment(1L, request, 1L, "admin@hyrrapp.com");

        assertThat(response.getName()).isEqualTo("Staging Updated");
        assertThat(response.getDescription()).isEqualTo("Updated staging description");
        verify(auditLogService).logAction(eq(1L), eq("admin@hyrrapp.com"), eq(1L), eq("staging"), eq("ENVIRONMENT_UPDATED"), anyString());
    }

    @Test
    @DisplayName("updateEnvironmentStatus cannot deactivate default or active runtime environment")
    void updateEnvironmentStatus_DefaultOrRuntime_ThrowsBadRequest() {
        sampleEnv.setDefault(true);
        when(environmentRepository.findById(1L)).thenReturn(Optional.of(sampleEnv));

        assertThatThrownBy(() -> environmentService.updateEnvironmentStatus(1L, EnvironmentStatus.INACTIVE, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot deactivate the default environment");

        sampleEnv.setDefault(false);
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("staging");

        assertThatThrownBy(() -> environmentService.updateEnvironmentStatus(1L, EnvironmentStatus.INACTIVE, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot deactivate the active runtime environment");
    }

    @Test
    @DisplayName("archiveEnvironment cannot archive default or active runtime environment")
    void archiveEnvironment_DefaultOrRuntime_ThrowsBadRequest() {
        sampleEnv.setDefault(true);
        when(environmentRepository.findById(1L)).thenReturn(Optional.of(sampleEnv));

        assertThatThrownBy(() -> environmentService.archiveEnvironment(1L, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot archive the default environment");

        sampleEnv.setDefault(false);
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("staging");

        assertThatThrownBy(() -> environmentService.archiveEnvironment(1L, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot archive the active runtime environment");
    }

    @Test
    @DisplayName("updateFeatureEnvironmentConfig modifies flag enabled state for single environment independently")
    void updateFeatureEnvironmentConfig_Success() {
        when(environmentRepository.findById(1L)).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findById(10L)).thenReturn(Optional.of(sampleFlag));

        FeatureFlagEnvironmentConfig existingConfig = FeatureFlagEnvironmentConfig.builder()
                .id(100L)
                .featureFlag(sampleFlag)
                .environment(sampleEnv)
                .enabled(false)
                .build();

        when(configRepository.findByFeatureFlagIdAndEnvironmentId(10L, 1L))
                .thenReturn(Optional.of(existingConfig));
        when(configRepository.save(any(FeatureFlagEnvironmentConfig.class)))
                .thenAnswer(i -> i.getArgument(0));

        UpdateFeatureEnvironmentConfigRequest req = UpdateFeatureEnvironmentConfigRequest.builder()
                .enabled(true)
                .build();

        FeatureEnvironmentConfigResponse response = environmentService.updateFeatureEnvironmentConfig(
                1L, 10L, req, 1L, "admin@hyrrapp.com"
        );

        assertThat(response.isEnabled()).isTrue();
        assertThat(response.getEnvironmentKey()).isEqualTo("staging");
        assertThat(response.getFeatureFlagKey()).isEqualTo("AI_RESUME_PARSER");
        verify(auditLogService).logAction(eq(1L), eq("admin@hyrrapp.com"), eq(10L), eq("AI_RESUME_PARSER"), eq("FEATURE_ENV_CONFIG_UPDATED"), anyString());
    }

    @Test
    @DisplayName("isFeatureEnabled returns false safely if flag, environment, or config missing")
    void isFeatureEnabled_SafeDefaults() {
        // Flag does not exist
        when(featureFlagRepository.findByFlagKey("NON_EXISTENT")).thenReturn(Optional.empty());
        assertThat(environmentService.isFeatureEnabled("NON_EXISTENT", "production")).isFalse();

        // Flag exists, but environment missing or inactive
        when(featureFlagRepository.findByFlagKey("AI_RESUME_PARSER")).thenReturn(Optional.of(sampleFlag));
        when(environmentRepository.findByKey("inactive_env")).thenReturn(Optional.of(Environment.builder()
                .key("inactive_env")
                .status(EnvironmentStatus.INACTIVE)
                .build()));
        assertThat(environmentService.isFeatureEnabled("AI_RESUME_PARSER", "inactive_env")).isFalse();

        // Environment active, config enabled
        when(environmentRepository.findByKey("staging")).thenReturn(Optional.of(sampleEnv));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("AI_RESUME_PARSER", "staging"))
                .thenReturn(Optional.of(FeatureFlagEnvironmentConfig.builder().enabled(true).build()));
        assertThat(environmentService.isFeatureEnabled("AI_RESUME_PARSER", "staging")).isTrue();
    }
}
