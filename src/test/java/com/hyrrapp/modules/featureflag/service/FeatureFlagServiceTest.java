package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagStatus;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.service.impl.FeatureFlagServiceImpl;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeatureFlagServiceTest {

    @Mock
    private FeatureFlagRepository featureFlagRepository;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @Mock
    private SuperAdminAuditLogRepository auditLogRepository;

    @InjectMocks
    private FeatureFlagServiceImpl featureFlagService;

    private FeatureFlag sampleFlag;

    @BeforeEach
    void setUp() {
        sampleFlag = FeatureFlag.builder()
                .id(1L)
                .name("AI Resume Parser")
                .flagKey("AI_RESUME_PARSER")
                .description("Parse candidate resumes automatically")
                .category("AI & Automation")
                .owner("Platform Team")
                .enabled(false)
                .status(FeatureFlagStatus.DISABLED)
                .version(0L)
                .environment("Production")
                .targetingScope("All Tenants")
                .rolloutPercentage(0)
                .createdBy("admin@hyrrapp.com")
                .updatedBy("admin@hyrrapp.com")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Create Feature Flag - Defaults to Disabled and 0% rollout")
    void createFeatureFlag_DefaultsToDisabled() {
        CreateFeatureFlagRequest request = CreateFeatureFlagRequest.builder()
                .name("New Test Flag")
                .flagKey("NEW_TEST_FLAG")
                .description("Test Description")
                .category("Recruitment")
                .owner("Recruitment Team")
                .enabled(false)
                .build();

        when(featureFlagRepository.existsByFlagKey("NEW_TEST_FLAG")).thenReturn(false);
        when(featureFlagRepository.save(any(FeatureFlag.class))).thenAnswer(inv -> {
            FeatureFlag flag = inv.getArgument(0);
            flag.setId(10L);
            return flag;
        });

        FeatureFlagResponse response = featureFlagService.createFeatureFlag(request, "superadmin@hyrrapp.com", 1L);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getFlagKey()).isEqualTo("NEW_TEST_FLAG");
        assertThat(response.isEnabled()).isFalse();
        assertThat(response.getStatus()).isEqualTo("Disabled");
        assertThat(response.getLifecycleStatus()).isEqualTo(FeatureFlagStatus.DISABLED);

        verify(auditLogService).logAction(eq(1L), eq("superadmin@hyrrapp.com"), eq(10L), eq("NEW_TEST_FLAG"),
                eq("FEATURE_FLAG_CREATED"), anyString());
    }

    @Test
    @DisplayName("Create Feature Flag - Duplicate Key Rejection")
    void createFeatureFlag_DuplicateKey_ThrowsException() {
        CreateFeatureFlagRequest request = CreateFeatureFlagRequest.builder()
                .name("AI Resume Parser Duplicate")
                .flagKey("AI_RESUME_PARSER")
                .category("AI & Automation")
                .build();

        when(featureFlagRepository.existsByFlagKey("AI_RESUME_PARSER")).thenReturn(true);

        assertThatThrownBy(() -> featureFlagService.createFeatureFlag(request, "admin@hyrrapp.com", 1L))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("AI_RESUME_PARSER");

        verify(featureFlagRepository, never()).save(any());
    }

    @Test
    @DisplayName("Update Feature Flag - Valid Update Preserves Key and Audits Changes")
    void updateFeatureFlag_Success() {
        UpdateFeatureFlagRequest request = UpdateFeatureFlagRequest.builder()
                .name("Updated AI Parser")
                .description("Updated description")
                .category("Integrations")
                .owner("Integrations Team")
                .version(0L)
                .build();

        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(sampleFlag));
        when(featureFlagRepository.save(any(FeatureFlag.class))).thenAnswer(inv -> inv.getArgument(0));

        FeatureFlagResponse response = featureFlagService.updateFeatureFlag(1L, request, "updater@hyrrapp.com", 2L);

        assertThat(response.getName()).isEqualTo("Updated AI Parser");
        assertThat(response.getCategory()).isEqualTo("Integrations");
        assertThat(response.getFlagKey()).isEqualTo("AI_RESUME_PARSER"); // Unchanged

        verify(auditLogService).logAction(eq(2L), eq("updater@hyrrapp.com"), eq(1L), eq("AI_RESUME_PARSER"),
                eq("FEATURE_FLAG_UPDATED"), anyString());
    }

    @Test
    @DisplayName("Update Feature Flag - Optimistic Lock Conflict Throws Exception")
    void updateFeatureFlag_VersionMismatch_ThrowsOptimisticLockException() {
        UpdateFeatureFlagRequest request = UpdateFeatureFlagRequest.builder()
                .name("Stale Update")
                .category("Recruitment")
                .version(99L) // Stale version
                .build();

        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(sampleFlag));

        assertThatThrownBy(() -> featureFlagService.updateFeatureFlag(1L, request, "updater@hyrrapp.com", 2L))
                .isInstanceOf(OptimisticLockException.class);

        verify(featureFlagRepository, never()).save(any());
    }

    @Test
    @DisplayName("Enable Feature Flag - Updates Enabled and Status to ACTIVE")
    void updateFeatureFlagStatus_Enable() {
        UpdateFeatureFlagStatusRequest request = UpdateFeatureFlagStatusRequest.builder()
                .enabled(true)
                .reason("Platform rollout approved")
                .build();

        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(sampleFlag));
        when(featureFlagRepository.save(any(FeatureFlag.class))).thenAnswer(inv -> inv.getArgument(0));

        FeatureFlagResponse response = featureFlagService.updateFeatureFlagStatus(1L, request, "admin@hyrrapp.com", 1L);

        assertThat(response.isEnabled()).isTrue();
        assertThat(response.getStatus()).isEqualTo("Enabled");
        assertThat(response.getLifecycleStatus()).isEqualTo(FeatureFlagStatus.ACTIVE);

        verify(auditLogService).logAction(eq(1L), eq("admin@hyrrapp.com"), eq(1L), eq("AI_RESUME_PARSER"),
                eq("FEATURE_FLAG_ENABLED"), contains("Platform rollout approved"));
    }

    @Test
    @DisplayName("Disable Feature Flag - Updates Enabled and Status to DISABLED")
    void updateFeatureFlagStatus_Disable() {
        sampleFlag.setEnabled(true);
        sampleFlag.setStatus(FeatureFlagStatus.ACTIVE);

        UpdateFeatureFlagStatusRequest request = UpdateFeatureFlagStatusRequest.builder()
                .enabled(false)
                .reason("Disabling due to maintenance")
                .build();

        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(sampleFlag));
        when(featureFlagRepository.save(any(FeatureFlag.class))).thenAnswer(inv -> inv.getArgument(0));

        FeatureFlagResponse response = featureFlagService.updateFeatureFlagStatus(1L, request, "admin@hyrrapp.com", 1L);

        assertThat(response.isEnabled()).isFalse();
        assertThat(response.getStatus()).isEqualTo("Disabled");
        assertThat(response.getLifecycleStatus()).isEqualTo(FeatureFlagStatus.DISABLED);

        verify(auditLogService).logAction(eq(1L), eq("admin@hyrrapp.com"), eq(1L), eq("AI_RESUME_PARSER"),
                eq("FEATURE_FLAG_DISABLED"), contains("maintenance"));
    }

    @Test
    @DisplayName("Archive Feature Flag - Sets ARCHIVED, disables flag, sets archivedAt")
    void archiveFeatureFlag_Success() {
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(sampleFlag));
        when(featureFlagRepository.save(any(FeatureFlag.class))).thenAnswer(inv -> inv.getArgument(0));

        FeatureFlagResponse response = featureFlagService.archiveFeatureFlag(1L, "End of feature lifecycle", "admin@hyrrapp.com", 1L);

        assertThat(response.isEnabled()).isFalse();
        assertThat(response.getStatus()).isEqualTo("Archived");
        assertThat(response.getLifecycleStatus()).isEqualTo(FeatureFlagStatus.ARCHIVED);
        assertThat(response.getArchivedAt()).isNotNull();

        verify(auditLogService).logAction(eq(1L), eq("admin@hyrrapp.com"), eq(1L), eq("AI_RESUME_PARSER"),
                eq("FEATURE_FLAG_ARCHIVED"), contains("End of feature lifecycle"));
    }

    @Test
    @DisplayName("Enable Archived Flag - Prevented with BadRequestException")
    void enableArchivedFlag_FailsSafe() {
        sampleFlag.setStatus(FeatureFlagStatus.ARCHIVED);
        sampleFlag.setEnabled(false);

        UpdateFeatureFlagStatusRequest request = UpdateFeatureFlagStatusRequest.builder()
                .enabled(true)
                .build();

        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(sampleFlag));

        assertThatThrownBy(() -> featureFlagService.updateFeatureFlagStatus(1L, request, "admin@hyrrapp.com", 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot enable an archived feature flag");

        verify(featureFlagRepository, never()).save(any());
    }

    @Test
    @DisplayName("Get Feature Flag By ID - Not Found Throws ResourceNotFoundException")
    void getFeatureFlagById_NotFound_ThrowsException() {
        when(featureFlagRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> featureFlagService.getFeatureFlagById(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    @DisplayName("Get Feature Flag Stats - Returns Real Counts")
    void getFeatureFlagStats_ReturnsAccurateCounts() {
        when(featureFlagRepository.count()).thenReturn(10L);
        when(featureFlagRepository.countByEnabled(true)).thenReturn(6L);
        when(featureFlagRepository.countByStatus(FeatureFlagStatus.DISABLED)).thenReturn(3L);
        when(featureFlagRepository.countByStatus(FeatureFlagStatus.ARCHIVED)).thenReturn(1L);

        FeatureFlagStatsResponse stats = featureFlagService.getFeatureFlagStats();

        assertThat(stats.getTotalFlags()).isEqualTo(10L);
        assertThat(stats.getEnabledFlags()).isEqualTo(6L);
        assertThat(stats.getDisabledFlags()).isEqualTo(3L);
        assertThat(stats.getArchivedFlags()).isEqualTo(1L);
    }
}
