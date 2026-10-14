package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.impl.CompanyOverrideServiceImpl;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompanyOverrideServiceTest {

    @Mock
    private FeatureFlagCompanyOverrideRepository overrideRepository;

    @Mock
    private FeatureFlagCompanyOverrideHistoryRepository historyRepository;

    @Mock
    private FeatureFlagRepository featureFlagRepository;

    @Mock
    private EnvironmentRepository environmentRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyOverrideCacheService cacheService;

    @Mock
    private FeatureEvaluationEngine evaluationEngine;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    private Clock fixedClock;
    private CompanyOverrideService companyOverrideService;

    private Company sampleCompany;
    private FeatureFlag sampleFlag;
    private Environment sampleEnv;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(Instant.parse("2026-10-11T12:00:00Z"), ZoneOffset.UTC);
        CompanyOverrideServiceImpl impl = new CompanyOverrideServiceImpl(
                overrideRepository,
                historyRepository,
                companyRepository,
                featureFlagRepository,
                environmentRepository,
                cacheService,
                auditLogService,
                evaluationEngine
        );
        impl.setClock(fixedClock);
        companyOverrideService = impl;

        sampleCompany = Company.builder()
                .id(100L)
                .name("Acme Corp")
                .build();

        sampleFlag = FeatureFlag.builder()
                .id(1L)
                .flagKey("ADVANCED_SEARCH")
                .name("Advanced Search")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build();

        sampleEnv = Environment.builder()
                .id(10L)
                .key("production")
                .name("Production")
                .status(EnvironmentStatus.ACTIVE)
                .build();
    }

    @Test
    @DisplayName("Create override: Success with immediate ACTIVE status")
    void createOverride_immediateActive_success() {
        CreateCompanyOverrideRequest request = CreateCompanyOverrideRequest.builder()
                .companyId(100L)
                .featureFlagId(1L)
                .environmentId(10L)
                .overrideType(CompanyOverrideType.ENABLE)
                .reason("Enterprise pilot access")
                .build();

        when(companyRepository.findById(100L)).thenReturn(Optional.of(sampleCompany));
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(sampleFlag));
        when(environmentRepository.findById(10L)).thenReturn(Optional.of(sampleEnv));
        when(overrideRepository.findExactOverride(eq(100L), eq(1L), eq(10L), any())).thenReturn(Optional.empty());

        when(overrideRepository.save(any(FeatureFlagCompanyOverride.class))).thenAnswer(invocation -> {
            FeatureFlagCompanyOverride saved = invocation.getArgument(0);
            saved.setId(500L);
            return saved;
        });

        CompanyOverrideResponse response = companyOverrideService.createOverride(request, 1L, "admin@hyrrapp.com");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(500L);
        assertThat(response.getStatus()).isEqualTo(CompanyOverrideStatus.ACTIVE);
        assertThat(response.getOverrideType()).isEqualTo(CompanyOverrideType.ENABLE);
        verify(cacheService).evict(100L, 1L, 10L);
        verify(historyRepository).save(any(FeatureFlagCompanyOverrideHistory.class));
    }

    @Test
    @DisplayName("Create override: Duplicate active override throws ConflictException")
    void createOverride_duplicateConflict_throwsConflict() {
        CreateCompanyOverrideRequest request = CreateCompanyOverrideRequest.builder()
                .companyId(100L)
                .featureFlagId(1L)
                .overrideType(CompanyOverrideType.ENABLE)
                .reason("Duplicate test")
                .build();

        when(companyRepository.findById(100L)).thenReturn(Optional.of(sampleCompany));
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(sampleFlag));

        FeatureFlagCompanyOverride existing = FeatureFlagCompanyOverride.builder()
                .id(999L)
                .status(CompanyOverrideStatus.ACTIVE)
                .build();
        when(overrideRepository.findExactOverride(eq(100L), eq(1L), isNull(), any())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> companyOverrideService.createOverride(request, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("override already exists");
    }

    @Test
    @DisplayName("Create override: Target archived feature flag throws BadRequestException")
    void createOverride_archivedFeature_throwsBadRequest() {
        sampleFlag.setStatus(FeatureFlagStatus.ARCHIVED);

        CreateCompanyOverrideRequest request = CreateCompanyOverrideRequest.builder()
                .companyId(100L)
                .featureFlagId(1L)
                .overrideType(CompanyOverrideType.ENABLE)
                .reason("Invalid test")
                .build();

        when(companyRepository.findById(100L)).thenReturn(Optional.of(sampleCompany));
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(sampleFlag));

        assertThatThrownBy(() -> companyOverrideService.createOverride(request, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot create an override for an archived feature flag");
    }

    @Test
    @DisplayName("Revoke override: Successfully changes status to REVOKED and evicts cache")
    void revokeOverride_success() {
        FeatureFlagCompanyOverride override = FeatureFlagCompanyOverride.builder()
                .id(500L)
                .company(sampleCompany)
                .featureFlag(sampleFlag)
                .environment(sampleEnv)
                .overrideType(CompanyOverrideType.ENABLE)
                .status(CompanyOverrideStatus.ACTIVE)
                .reason("Initial pilot")
                .build();

        when(overrideRepository.findById(500L)).thenReturn(Optional.of(override));
        when(overrideRepository.save(any(FeatureFlagCompanyOverride.class))).thenReturn(override);

        CompanyOverrideResponse res = companyOverrideService.revokeOverride(500L, 1L, "admin@hyrrapp.com");

        assertThat(res.getStatus()).isEqualTo(CompanyOverrideStatus.REVOKED);
        verify(cacheService).evict(100L, 1L, 10L);
        verify(historyRepository).save(any(FeatureFlagCompanyOverrideHistory.class));
    }

    @Test
    @DisplayName("Update override: Updates percentage and reason correctly")
    void updateOverride_rolloutPercentage_success() {
        FeatureFlagCompanyOverride override = FeatureFlagCompanyOverride.builder()
                .id(500L)
                .company(sampleCompany)
                .featureFlag(sampleFlag)
                .environment(sampleEnv)
                .overrideType(CompanyOverrideType.ROLLOUT_PERCENTAGE)
                .rolloutPercentage(25)
                .status(CompanyOverrideStatus.ACTIVE)
                .reason("Phase 1 rollout")
                .build();

        UpdateCompanyOverrideRequest updateReq = UpdateCompanyOverrideRequest.builder()
                .overrideType(CompanyOverrideType.ROLLOUT_PERCENTAGE)
                .rolloutPercentage(50)
                .reason("Expanding to phase 2")
                .build();

        when(overrideRepository.findById(500L)).thenReturn(Optional.of(override));
        when(overrideRepository.save(any(FeatureFlagCompanyOverride.class))).thenReturn(override);

        CompanyOverrideResponse res = companyOverrideService.updateOverride(500L, updateReq, 1L, "admin@hyrrapp.com");

        assertThat(res.getRolloutPercentage()).isEqualTo(50);
        assertThat(res.getReason()).isEqualTo("Expanding to phase 2");
        verify(cacheService).evict(100L, 1L, 10L);
    }
}
