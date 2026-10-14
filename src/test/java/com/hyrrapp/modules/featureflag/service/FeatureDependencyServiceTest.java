package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagDependencyHistoryRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagDependencyRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.service.impl.FeatureDependencyServiceImpl;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeatureDependencyServiceTest {

    @Mock
    private FeatureFlagDependencyRepository dependencyRepository;

    @Mock
    private FeatureFlagDependencyHistoryRepository historyRepository;

    @Mock
    private FeatureFlagRepository featureFlagRepository;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @Mock
    private FeatureEvaluationEngine evaluationEngine;

    @InjectMocks
    private FeatureDependencyServiceImpl dependencyService;

    private FeatureFlag flagA;
    private FeatureFlag flagB;
    private FeatureFlag flagC;

    @BeforeEach
    void setUp() {
        flagA = FeatureFlag.builder()
                .id(1L)
                .flagKey("FLAG_A")
                .name("Feature Flag A")
                .status(FeatureFlagStatus.ACTIVE)
                .build();

        flagB = FeatureFlag.builder()
                .id(2L)
                .flagKey("FLAG_B")
                .name("Feature Flag B")
                .status(FeatureFlagStatus.ACTIVE)
                .build();

        flagC = FeatureFlag.builder()
                .id(3L)
                .flagKey("FLAG_C")
                .name("Feature Flag C")
                .status(FeatureFlagStatus.ACTIVE)
                .build();
    }

    @Test
    @DisplayName("Successfully create an active feature dependency when no cycles or duplicates exist")
    void shouldCreateDependencySuccessfully() {
        CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(1L)
                .requiredFlagId(2L)
                .description("Flag A requires Flag B")
                .build();

        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(flagA));
        when(featureFlagRepository.findById(2L)).thenReturn(Optional.of(flagB));
        when(dependencyRepository.findByDependentFlagIdAndRequiredFlagId(1L, 2L)).thenReturn(Optional.empty());
        when(dependencyRepository.findByDependentFlagIdAndStatus(any(), eq(DependencyStatus.ACTIVE))).thenReturn(Collections.emptyList());

        FeatureFlagDependency saved = FeatureFlagDependency.builder()
                .id(100L)
                .dependentFlag(flagA)
                .requiredFlag(flagB)
                .status(DependencyStatus.ACTIVE)
                .description("Flag A requires Flag B")
                .createdBy("admin@hyrrapp.com")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        when(dependencyRepository.save(any(FeatureFlagDependency.class))).thenReturn(saved);

        FeatureDependencyResponse response = dependencyService.createDependency(request, 99L, "admin@hyrrapp.com");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getDependentFlagKey()).isEqualTo("FLAG_A");
        assertThat(response.getRequiredFlagKey()).isEqualTo("FLAG_B");
        assertThat(response.getStatus()).isEqualTo(DependencyStatus.ACTIVE);

        verify(historyRepository).save(any(FeatureFlagDependencyHistory.class));
        verify(auditLogService).logAction(eq(99L), eq("admin@hyrrapp.com"), any(), any(), eq("FEATURE_DEPENDENCY_CREATED"), any());
    }

    @Test
    @DisplayName("Reject self-dependency (depId == reqId)")
    void shouldRejectSelfDependency() {
        CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(1L)
                .requiredFlagId(1L)
                .description("Self dependency")
                .build();

        assertThatThrownBy(() -> dependencyService.createDependency(request, 99L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("cannot depend on itself");

        verifyNoInteractions(dependencyRepository);
    }

    @Test
    @DisplayName("Reject creation when dependent feature flag does not exist")
    void shouldRejectWhenDependentFeatureNotFound() {
        CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(999L)
                .requiredFlagId(2L)
                .build();

        when(featureFlagRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> dependencyService.createDependency(request, 99L, "admin@hyrrapp.com"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Dependent feature flag not found");
    }

    @Test
    @DisplayName("Reject creation when required feature flag does not exist")
    void shouldRejectWhenRequiredFeatureNotFound() {
        CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(1L)
                .requiredFlagId(999L)
                .build();

        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(flagA));
        when(featureFlagRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> dependencyService.createDependency(request, 99L, "admin@hyrrapp.com"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Required feature flag not found");
    }

    @Test
    @DisplayName("Reject creation when dependent feature is ARCHIVED")
    void shouldRejectWhenDependentFlagIsArchived() {
        flagA.setStatus(FeatureFlagStatus.ARCHIVED);
        CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(1L)
                .requiredFlagId(2L)
                .build();

        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(flagA));
        when(featureFlagRepository.findById(2L)).thenReturn(Optional.of(flagB));

        assertThatThrownBy(() -> dependencyService.createDependency(request, 99L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("archived dependent feature");
    }

    @Test
    @DisplayName("Reject creation when required feature is ARCHIVED")
    void shouldRejectWhenRequiredFlagIsArchived() {
        flagB.setStatus(FeatureFlagStatus.ARCHIVED);
        CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(1L)
                .requiredFlagId(2L)
                .build();

        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(flagA));
        when(featureFlagRepository.findById(2L)).thenReturn(Optional.of(flagB));

        assertThatThrownBy(() -> dependencyService.createDependency(request, 99L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("archived required feature");
    }

    @Test
    @DisplayName("Reject creation when duplicate active dependency exists")
    void shouldRejectDuplicateActiveDependency() {
        CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(1L)
                .requiredFlagId(2L)
                .build();

        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(flagA));
        when(featureFlagRepository.findById(2L)).thenReturn(Optional.of(flagB));

        FeatureFlagDependency existing = FeatureFlagDependency.builder()
                .id(50L)
                .dependentFlag(flagA)
                .requiredFlag(flagB)
                .status(DependencyStatus.ACTIVE)
                .build();
        when(dependencyRepository.findByDependentFlagIdAndRequiredFlagId(1L, 2L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> dependencyService.createDependency(request, 99L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Active dependency already exists");
    }

    @Test
    @DisplayName("Reactivate inactive dependency when duplicate creation is requested")
    void shouldReactivateInactiveDependency() {
        CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(1L)
                .requiredFlagId(2L)
                .description("Reactivating Flag A requires Flag B")
                .build();

        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(flagA));
        when(featureFlagRepository.findById(2L)).thenReturn(Optional.of(flagB));

        FeatureFlagDependency existing = FeatureFlagDependency.builder()
                .id(50L)
                .dependentFlag(flagA)
                .requiredFlag(flagB)
                .status(DependencyStatus.INACTIVE)
                .build();
        when(dependencyRepository.findByDependentFlagIdAndRequiredFlagId(1L, 2L)).thenReturn(Optional.of(existing));
        when(dependencyRepository.save(existing)).thenReturn(existing);

        FeatureDependencyResponse response = dependencyService.createDependency(request, 99L, "admin@hyrrapp.com");

        assertThat(response).isNotNull();
        assertThat(existing.getStatus()).isEqualTo(DependencyStatus.ACTIVE);
        verify(historyRepository).save(any(FeatureFlagDependencyHistory.class));
        verify(auditLogService).logAction(eq(99L), eq("admin@hyrrapp.com"), any(), any(), eq("FEATURE_DEPENDENCY_REACTIVATED"), any());
    }

    @Test
    @DisplayName("Reject direct circular dependency: A requires B, and B tries to require A")
    void shouldRejectDirectCircularDependency() {
        // Existing: A -> B
        // Request: B -> A
        CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(2L) // B
                .requiredFlagId(1L)  // A
                .build();

        when(featureFlagRepository.findById(2L)).thenReturn(Optional.of(flagB));
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(flagA));
        when(dependencyRepository.findByDependentFlagIdAndRequiredFlagId(2L, 1L)).thenReturn(Optional.empty());

        // Existing active dependency in DB: A (1) -> B (2)
        FeatureFlagDependency existingAtoB = FeatureFlagDependency.builder()
                .id(10L)
                .dependentFlag(flagA)
                .requiredFlag(flagB)
                .status(DependencyStatus.ACTIVE)
                .build();
        when(dependencyRepository.findByDependentFlagIdAndStatus(1L, DependencyStatus.ACTIVE)).thenReturn(List.of(existingAtoB));

        assertThatThrownBy(() -> dependencyService.createDependency(request, 99L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Circular dependency detected");
    }

    @Test
    @DisplayName("Reject multi-level circular dependency: A -> B, B -> C, and C tries to require A")
    void shouldRejectMultiLevelCircularDependency() {
        // Existing: A -> B, B -> C
        // Request: C -> A
        CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(3L) // C
                .requiredFlagId(1L)  // A
                .build();

        when(featureFlagRepository.findById(3L)).thenReturn(Optional.of(flagC));
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(flagA));
        when(featureFlagRepository.findById(2L)).thenReturn(Optional.of(flagB));
        when(dependencyRepository.findByDependentFlagIdAndRequiredFlagId(3L, 1L)).thenReturn(Optional.empty());

        FeatureFlagDependency depAtoB = FeatureFlagDependency.builder()
                .id(10L)
                .dependentFlag(flagA)
                .requiredFlag(flagB)
                .status(DependencyStatus.ACTIVE)
                .build();
        FeatureFlagDependency depBtoC = FeatureFlagDependency.builder()
                .id(11L)
                .dependentFlag(flagB)
                .requiredFlag(flagC)
                .status(DependencyStatus.ACTIVE)
                .build();

        when(dependencyRepository.findByDependentFlagIdAndStatus(1L, DependencyStatus.ACTIVE)).thenReturn(List.of(depAtoB));
        when(dependencyRepository.findByDependentFlagIdAndStatus(2L, DependencyStatus.ACTIVE)).thenReturn(List.of(depBtoC));

        assertThatThrownBy(() -> dependencyService.createDependency(request, 99L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Circular dependency detected");
    }

    @Test
    @DisplayName("Validate dependency returns valid=true when clean, valid=false when cycle exists")
    void shouldValidateDependencyCleanly() {
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(flagA));
        when(featureFlagRepository.findById(2L)).thenReturn(Optional.of(flagB));
        when(dependencyRepository.findByDependentFlagIdAndStatus(any(), eq(DependencyStatus.ACTIVE))).thenReturn(Collections.emptyList());

        DependencyValidationResult cleanResult = dependencyService.validateDependency(1L, 2L);
        assertThat(cleanResult.isValid()).isTrue();

        // Now test cycle detection
        FeatureFlagDependency existingAtoB = FeatureFlagDependency.builder()
                .id(10L)
                .dependentFlag(flagA)
                .requiredFlag(flagB)
                .status(DependencyStatus.ACTIVE)
                .build();
        when(dependencyRepository.findByDependentFlagIdAndStatus(1L, DependencyStatus.ACTIVE)).thenReturn(List.of(existingAtoB));

        DependencyValidationResult cycleResult = dependencyService.validateDependency(2L, 1L);
        assertThat(cycleResult.isValid()).isFalse();
        assertThat(cycleResult.getDetectedCycle()).isNotEmpty();
    }

    @Test
    @DisplayName("Deactivate an existing dependency successfully")
    void shouldDeactivateDependencySuccessfully() {
        FeatureFlagDependency dependency = FeatureFlagDependency.builder()
                .id(20L)
                .dependentFlag(flagA)
                .requiredFlag(flagB)
                .status(DependencyStatus.ACTIVE)
                .build();

        when(dependencyRepository.findById(20L)).thenReturn(Optional.of(dependency));
        when(dependencyRepository.save(dependency)).thenReturn(dependency);

        FeatureDependencyResponse response = dependencyService.deactivateDependency(20L, 99L, "admin@hyrrapp.com");

        assertThat(response).isNotNull();
        assertThat(dependency.getStatus()).isEqualTo(DependencyStatus.INACTIVE);
        verify(historyRepository).save(any(FeatureFlagDependencyHistory.class));
        verify(auditLogService).logAction(eq(99L), eq("admin@hyrrapp.com"), any(), any(), eq("FEATURE_DEPENDENCY_DEACTIVATED"), any());
    }

    @Test
    @DisplayName("Get dependency statistics accurately")
    void shouldGetStatsAccurately() {
        when(dependencyRepository.count()).thenReturn(10L);
        when(dependencyRepository.countByStatus(DependencyStatus.ACTIVE)).thenReturn(7L);
        when(dependencyRepository.countByStatus(DependencyStatus.INACTIVE)).thenReturn(3L);
        when(dependencyRepository.countDistinctFeaturesWithDependencies()).thenReturn(5L);

        FeatureDependencyStatsResponse stats = dependencyService.getDependencyStats();

        assertThat(stats.getTotalDependencies()).isEqualTo(10L);
        assertThat(stats.getActiveDependencies()).isEqualTo(7L);
        assertThat(stats.getInactiveDependencies()).isEqualTo(3L);
        assertThat(stats.getFeaturesWithDependencies()).isEqualTo(5L);
    }
}
