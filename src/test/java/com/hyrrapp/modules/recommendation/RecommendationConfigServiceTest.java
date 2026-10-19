package com.hyrrapp.modules.recommendation;

import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.config.RecommendationFeatureFlagKeys;
import com.hyrrapp.modules.recommendation.dto.config.RecommendationConfigResponse;
import com.hyrrapp.modules.recommendation.dto.config.RecommendationFeatureFlagDto;
import com.hyrrapp.modules.recommendation.dto.config.UpdateRecommendationConfigRequest;
import com.hyrrapp.modules.recommendation.entity.RecommendationConfig;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationConfigRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.impl.RecommendationConfigServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 04: Configuration & Feature Flag Service Tests")
class RecommendationConfigServiceTest {

    @Mock
    private RecommendationConfigRepository configRepository;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private ObjectProvider<FeatureEvaluationEngine> featureEvaluationEngineProvider;

    @Mock
    private ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private FeatureEvaluationEngine featureEvaluationEngine;

    private RecommendationConfigProperties properties;
    private RecommendationConfigServiceImpl configService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal companyOwnerPrincipal;

    @BeforeEach
    void setUp() {
        properties = new RecommendationConfigProperties();
        properties.setEngineEnabled(true);
        properties.setDefaultPageSize(10);
        properties.setMaxPageSize(50);
        properties.setMinMatchScore(35);
        properties.setCacheTtlMinutes(30);
        properties.setRefreshIntervalHours(24);

        lenient().when(cacheInvalidationServiceProvider.getIfAvailable()).thenReturn(cacheInvalidationService);

        configService = new RecommendationConfigServiceImpl(
                properties,
                configRepository,
                securityValidator,
                featureEvaluationEngineProvider,
                cacheInvalidationServiceProvider
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        companyOwnerPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("owner@company.com")
                .role(Role.COMPANY_OWNER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .build();
    }

    @Nested
    @DisplayName("Effective Configuration Resolution")
    class EffectiveConfigTests {

        @Test
        @DisplayName("Should return default property configuration when database has no overrides")
        void shouldReturnPropertiesWhenNoDatabaseRow() {
            when(configRepository.findGlobalConfig()).thenReturn(Optional.empty());

            RecommendationConfigResponse config = configService.getEffectiveConfig(adminPrincipal, null);

            assertNotNull(config);
            assertFalse(config.isTenantOverride());
            assertTrue(config.isEngineEnabled());
            assertTrue(config.isJobsEnabled());
            assertEquals(10, config.getDefaultPageSize());
            assertEquals(50, config.getMaxPageSize());
            assertEquals(35, config.getMinMatchScore());
        }

        @Test
        @DisplayName("Should return merged database configuration when global row exists")
        void shouldMergeGlobalConfigFromDatabase() {
            RecommendationConfig entity = new RecommendationConfig();
            entity.setCompanyId(null);
            entity.setEngineEnabled(true);
            entity.setJobsEnabled(true);
            entity.setSimilarJobsEnabled(false);
            entity.setDefaultPageSize(15);
            entity.setMaxPageSize(45);
            entity.setMinMatchScore(40);

            when(configRepository.findGlobalConfig()).thenReturn(Optional.of(entity));

            RecommendationConfigResponse config = configService.getEffectiveConfig(adminPrincipal, null);

            assertNotNull(config);
            assertFalse(config.isTenantOverride());
            assertTrue(config.isEngineEnabled());
            assertTrue(config.isJobsEnabled());
            assertFalse(config.isSimilarJobsEnabled());
            assertEquals(15, config.getDefaultPageSize());
            assertEquals(45, config.getMaxPageSize());
            assertEquals(40, config.getMinMatchScore());
        }

        @Test
        @DisplayName("Should return tenant-specific configuration when company override exists")
        void shouldReturnTenantConfigWhenCompanyOverrideExists() {
            RecommendationConfig tenantEntity = new RecommendationConfig();
            tenantEntity.setCompanyId(101L);
            tenantEntity.setEngineEnabled(true);
            tenantEntity.setCandidatesEnabled(false);
            tenantEntity.setDefaultPageSize(20);
            tenantEntity.setMaxPageSize(60);
            tenantEntity.setMinMatchScore(45);

            when(configRepository.findByCompanyId(101L)).thenReturn(Optional.of(tenantEntity));

            RecommendationConfigResponse config = configService.getEffectiveConfig(companyOwnerPrincipal, 101L);

            assertNotNull(config);
            assertTrue(config.isTenantOverride());
            assertEquals(101L, config.getCompanyId());
            assertFalse(config.isCandidatesEnabled());
            assertEquals(20, config.getDefaultPageSize());
        }
    }

    @Nested
    @DisplayName("Configuration Mutation & Cache Invalidation")
    class MutationTests {

        @Test
        @DisplayName("Should update global configuration and evict cache")
        void shouldUpdateGlobalConfig() {
            UpdateRecommendationConfigRequest request = new UpdateRecommendationConfigRequest();
            request.setEngineEnabled(true);
            request.setJobsEnabled(true);
            request.setDefaultPageSize(12);
            request.setMaxPageSize(40);
            request.setMinMatchScore(38);

            when(configRepository.findGlobalConfig()).thenReturn(Optional.empty());
            when(configRepository.save(any(RecommendationConfig.class))).thenAnswer(invocation -> invocation.getArgument(0));

            RecommendationConfigResponse updated = configService.updateGlobalConfig(adminPrincipal, request);

            assertNotNull(updated);
            assertFalse(updated.isTenantOverride());
            assertEquals(12, updated.getDefaultPageSize());
            assertEquals(40, updated.getMaxPageSize());
            verify(configRepository).save(any(RecommendationConfig.class));
            verify(cacheInvalidationService).invalidateSuperAdminDashboard();
        }

        @Test
        @DisplayName("Should update tenant configuration correctly")
        void shouldUpdateTenantConfig() {
            UpdateRecommendationConfigRequest request = new UpdateRecommendationConfigRequest();
            request.setEngineEnabled(false);
            request.setCandidatesEnabled(false);
            request.setDefaultPageSize(5);
            request.setMaxPageSize(25);
            request.setMinMatchScore(50);

            when(configRepository.findByCompanyId(202L)).thenReturn(Optional.empty());
            when(configRepository.save(any(RecommendationConfig.class))).thenAnswer(invocation -> invocation.getArgument(0));

            RecommendationConfigResponse updated = configService.updateTenantConfig(companyOwnerPrincipal, 202L, request);

            assertNotNull(updated);
            assertTrue(updated.isTenantOverride());
            assertEquals(202L, updated.getCompanyId());
            assertFalse(updated.isEngineEnabled());
            assertFalse(updated.isCandidatesEnabled());
            verify(configRepository).save(any(RecommendationConfig.class));
            verify(securityValidator).assertCompanyTenantAccess(companyOwnerPrincipal, 202L);
        }
    }

    @Nested
    @DisplayName("Feature Flag Evaluation & Source Introspection")
    class FeatureFlagTests {

        @Test
        @DisplayName("Should return true for engine enabled when feature flags and properties are active")
        void shouldEvaluateEngineEnabledTrue() {
            when(featureEvaluationEngineProvider.getIfAvailable()).thenReturn(featureEvaluationEngine);
            when(featureEvaluationEngine.isEnabled(eq(RecommendationFeatureFlagKeys.ENGINE_ENABLED), any())).thenReturn(true);

            boolean enabled = configService.isEngineEnabled(null);
            assertTrue(enabled);
        }

        @Test
        @DisplayName("Should return false for engine enabled when flag is false")
        void shouldEvaluateEngineEnabledFalse() {
            when(featureEvaluationEngineProvider.getIfAvailable()).thenReturn(featureEvaluationEngine);
            when(featureEvaluationEngine.isEnabled(eq(RecommendationFeatureFlagKeys.ENGINE_ENABLED), any())).thenReturn(false);

            boolean enabled = configService.isEngineEnabled(null);
            assertFalse(enabled);
        }

        @Test
        @DisplayName("Should evaluate category flag properly for specific category")
        void shouldEvaluateCategoryFlag() {
            when(featureEvaluationEngineProvider.getIfAvailable()).thenReturn(featureEvaluationEngine);
            lenient().when(featureEvaluationEngine.isEnabled(eq(RecommendationFeatureFlagKeys.ENGINE_ENABLED), any())).thenReturn(true);
            when(featureEvaluationEngine.isEnabled(eq(RecommendationFeatureFlagKeys.CATEGORY_JOBS_ENABLED), any())).thenReturn(true);
            when(featureEvaluationEngine.isEnabled(eq(RecommendationFeatureFlagKeys.CATEGORY_CANDIDATES_ENABLED), any())).thenReturn(false);

            assertTrue(configService.isCategoryEnabled(RecommendationCategory.JOBS, null));
            assertFalse(configService.isCategoryEnabled(RecommendationCategory.CANDIDATES, null));
        }

        @Test
        @DisplayName("Should list all recommendation feature flags")
        void shouldListAllFeatureFlags() {
            when(configRepository.findGlobalConfig()).thenReturn(Optional.empty());
            when(featureEvaluationEngineProvider.getIfAvailable()).thenReturn(null);

            List<RecommendationFeatureFlagDto> flags = configService.getAvailableFeatureFlags(adminPrincipal, null);

            assertNotNull(flags);
            assertFalse(flags.isEmpty());
            assertEquals(10, flags.size()); // 1 engine + 9 categories
            assertTrue(flags.stream().anyMatch(f -> f.getFlagKey().equals(RecommendationFeatureFlagKeys.ENGINE_ENABLED)));
            assertTrue(flags.stream().anyMatch(f -> f.getFlagKey().equals(RecommendationFeatureFlagKeys.CATEGORY_JOBS_ENABLED)));
            assertTrue(flags.stream().anyMatch(f -> f.getFlagKey().equals(RecommendationFeatureFlagKeys.CATEGORY_CANDIDATES_ENABLED)));
        }
    }
}
