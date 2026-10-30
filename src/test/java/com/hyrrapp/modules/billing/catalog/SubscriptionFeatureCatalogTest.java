package com.hyrrapp.modules.billing.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.catalog.dto.*;
import com.hyrrapp.modules.billing.metering.UsageMetricEntity;
import com.hyrrapp.modules.billing.metering.UsageMetricRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscriptionFeatureCatalogTest {

    @Mock
    private FeatureCatalogEntryRepository catalogRepository;

    @Mock
    private UsageMetricRepository usageMetricRepository;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private SubscriptionFeatureCatalogServiceImpl catalogService;

    private FeatureCatalogEntryEntity sampleSubmissionFeature;
    private FeatureCatalogEntryEntity sampleMandatoryAuthFeature;

    @BeforeEach
    void setUp() {
        sampleSubmissionFeature = FeatureCatalogEntryEntity.builder()
                .id(1L)
                .featureKey("candidate.applications.submission")
                .displayName("Candidate Job Application Submissions")
                .description("Cumulative applications limit")
                .category(FeatureCategory.CANDIDATE_SERVICES)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.NUMERIC_LIMIT)
                .audience(FeatureAudience.INDIVIDUAL_USER)
                .configSchemaJson("{\"type\":\"integer\",\"minimum\":1,\"maximum\":1000,\"allowUnlimited\":true}")
                .defaultConfigJson("{\"limit\":25,\"isUnlimited\":false}")
                .supportedPlansJson("[\"FREE\",\"PRO\",\"PREMIUM\"]")
                .dependenciesJson("[\"platform.auth.basic\"]")
                .usageMetricKey("candidate.applications.total_submitted")
                .isMandatory(false)
                .schemaVersion(1)
                .status(FeatureStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        sampleMandatoryAuthFeature = FeatureCatalogEntryEntity.builder()
                .id(2L)
                .featureKey("platform.auth.basic")
                .displayName("Standard Authentication & User Profiles")
                .description("Core identity")
                .category(FeatureCategory.CORE_PLATFORM)
                .classification(FeatureClassification.MANDATORY_PLATFORM)
                .entitlementType(EntitlementType.BOOLEAN)
                .audience(FeatureAudience.ALL)
                .configSchemaJson("{\"type\":\"boolean\"}")
                .defaultConfigJson("{\"enabled\":true}")
                .supportedPlansJson("[\"FREE\",\"PRO\",\"PREMIUM\",\"ENTERPRISE\"]")
                .dependenciesJson("[]")
                .usageMetricKey(null)
                .isMandatory(true)
                .schemaVersion(1)
                .status(FeatureStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Should list features with search and filter criteria")
    void testListFeatures() {
        when(catalogRepository.searchFeatures(eq(FeatureCategory.CANDIDATE_SERVICES), any(), any(), any(), eq("applications")))
                .thenReturn(List.of(sampleSubmissionFeature));

        List<FeatureCatalogDto> results = catalogService.listFeatures(
                FeatureCategory.CANDIDATE_SERVICES,
                null,
                null,
                null,
                "applications"
        );

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getFeatureKey()).isEqualTo("candidate.applications.submission");
        assertThat(results.get(0).getCategory()).isEqualTo(FeatureCategory.CANDIDATE_SERVICES);
        assertThat(results.get(0).getDependencies()).containsExactly("platform.auth.basic");
    }

    @Test
    @DisplayName("Should retrieve feature by key when exists and throw when missing")
    void testGetFeatureByKey() {
        when(catalogRepository.findByFeatureKey("candidate.applications.submission"))
                .thenReturn(Optional.of(sampleSubmissionFeature));

        FeatureCatalogDto dto = catalogService.getFeatureByKey("candidate.applications.submission");
        assertThat(dto).isNotNull();
        assertThat(dto.getDisplayName()).isEqualTo("Candidate Job Application Submissions");

        when(catalogRepository.findByFeatureKey("non.existent.feature"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> catalogService.getFeatureByKey("non.existent.feature"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Should register new feature or update existing feature idempotently")
    void testRegisterOrUpdateFeature() {
        FeatureRegistrationRequest req = FeatureRegistrationRequest.builder()
                .featureKey("recruiter.talent_pools.custom_tags")
                .displayName("Custom Candidate Tags")
                .description("Tag candidates in pools")
                .category(FeatureCategory.TALENT_SOURCING)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.BOOLEAN)
                .audience(FeatureAudience.COMPANY)
                .configSchemaJson("{\"type\":\"boolean\"}")
                .defaultConfigJson("{\"enabled\":true}")
                .dependenciesJson("[\"recruiter.talent_pools.basic\"]")
                .isMandatory(false)
                .status(FeatureStatus.ACTIVE)
                .build();

        when(catalogRepository.findByFeatureKey("recruiter.talent_pools.custom_tags"))
                .thenReturn(Optional.empty());
        when(catalogRepository.save(any(FeatureCatalogEntryEntity.class)))
                .thenAnswer(inv -> {
                    FeatureCatalogEntryEntity entity = inv.getArgument(0);
                    entity.setId(10L);
                    return entity;
                });

        FeatureCatalogDto result = catalogService.registerOrUpdateFeature(req);
        assertThat(result).isNotNull();
        assertThat(result.getFeatureKey()).isEqualTo("recruiter.talent_pools.custom_tags");
        assertThat(result.getCategory()).isEqualTo(FeatureCategory.TALENT_SOURCING);
    }

    @Test
    @DisplayName("Should guard mandatory platform features from being disabled or demoted")
    void testGuardMandatoryPlatformFeatures() {
        when(catalogRepository.findByFeatureKey("platform.auth.basic"))
                .thenReturn(Optional.of(sampleMandatoryAuthFeature));

        // Attempting to set status to DISABLED
        assertThatThrownBy(() -> catalogService.updateFeatureStatus("platform.auth.basic", FeatureStatus.DISABLED))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot disable mandatory platform capability");

        // Attempting to delete mandatory feature
        assertThatThrownBy(() -> catalogService.deleteFeature("platform.auth.basic"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot delete mandatory platform or security capability");
    }

    @Test
    @DisplayName("Should prevent self-dependency during feature registration")
    void testPreventSelfDependency() {
        FeatureRegistrationRequest req = FeatureRegistrationRequest.builder()
                .featureKey("candidate.loop.test")
                .displayName("Loop Test")
                .category(FeatureCategory.CANDIDATE_SERVICES)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.BOOLEAN)
                .audience(FeatureAudience.INDIVIDUAL_USER)
                .dependenciesJson("[\"candidate.loop.test\"]")
                .build();

        when(catalogRepository.findByFeatureKey("candidate.loop.test"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> catalogService.registerOrUpdateFeature(req))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("cannot depend on itself");
    }

    @Test
    @DisplayName("Should prevent deleting feature when other features depend on it")
    void testPreventDeletingFeatureWithDependents() {
        when(catalogRepository.findByFeatureKey("platform.custom.helper"))
                .thenReturn(Optional.of(FeatureCatalogEntryEntity.builder()
                        .id(5L)
                        .featureKey("platform.custom.helper")
                        .displayName("Helper Feature")
                        .category(FeatureCategory.CORE_PLATFORM)
                        .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                        .entitlementType(EntitlementType.BOOLEAN)
                        .audience(FeatureAudience.ALL)
                        .isMandatory(false)
                        .status(FeatureStatus.ACTIVE)
                        .build()));

        when(catalogRepository.findAll()).thenReturn(List.of(
                FeatureCatalogEntryEntity.builder()
                        .featureKey("recruiter.advanced.tools")
                        .dependenciesJson("[\"platform.custom.helper\"]")
                        .build()
        ));

        assertThatThrownBy(() -> catalogService.deleteFeature("platform.custom.helper"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("because it is declared as a dependency by");
    }

    @Test
    @DisplayName("Should validate boolean feature configuration")
    void testValidateBooleanConfig() {
        when(catalogRepository.findByFeatureKey("platform.auth.basic"))
                .thenReturn(Optional.of(sampleMandatoryAuthFeature));

        FeatureValidationResultDto valid1 = catalogService.validateFeatureConfiguration(
                "platform.auth.basic", "{\"enabled\": true}"
        );
        assertThat(valid1.isValid()).isTrue();

        FeatureValidationResultDto valid2 = catalogService.validateFeatureConfiguration(
                "platform.auth.basic", "false"
        );
        assertThat(valid2.isValid()).isTrue();

        FeatureValidationResultDto invalid = catalogService.validateFeatureConfiguration(
                "platform.auth.basic", "{\"enabled\": \"not_a_boolean\"}"
        );
        assertThat(invalid.isValid()).isFalse();
        assertThat(invalid.getErrors()).anyMatch(e -> e.contains("Expected boolean value"));
    }

    @Test
    @DisplayName("Should validate numeric limit configuration against schema bounds")
    void testValidateNumericLimitConfig() {
        when(catalogRepository.findByFeatureKey("candidate.applications.submission"))
                .thenReturn(Optional.of(sampleSubmissionFeature));
        when(catalogRepository.existsByFeatureKey("platform.auth.basic")).thenReturn(true);

        // Valid limit within 1 - 1000
        FeatureValidationResultDto valid = catalogService.validateFeatureConfiguration(
                "candidate.applications.submission", "{\"limit\": 50, \"isUnlimited\": false}"
        );
        assertThat(valid.isValid()).isTrue();

        // Valid unlimited
        FeatureValidationResultDto validUnlimited = catalogService.validateFeatureConfiguration(
                "candidate.applications.submission", "{\"isUnlimited\": true}"
        );
        assertThat(validUnlimited.isValid()).isTrue();

        // Invalid: exceeds maximum 1000
        FeatureValidationResultDto outOfBounds = catalogService.validateFeatureConfiguration(
                "candidate.applications.submission", "{\"limit\": 5000, \"isUnlimited\": false}"
        );
        assertThat(outOfBounds.isValid()).isFalse();
        assertThat(outOfBounds.getErrors()).anyMatch(e -> e.contains("exceeds schema maximum 1000"));
    }

    @Test
    @DisplayName("Should validate structured configuration schema")
    void testValidateStructuredConfig() {
        FeatureCatalogEntryEntity structuredFeature = FeatureCatalogEntryEntity.builder()
                .id(3L)
                .featureKey("platform.audit.export")
                .category(FeatureCategory.CORE_PLATFORM)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.STRUCTURED_CONFIG)
                .audience(FeatureAudience.COMPANY)
                .configSchemaJson("{\"type\":\"object\",\"properties\":{\"retentionDays\":{\"type\":\"integer\"},\"format\":{\"type\":\"string\"}}}")
                .defaultConfigJson("{\"retentionDays\":90,\"format\":\"CSV\"}")
                .isMandatory(false)
                .status(FeatureStatus.ACTIVE)
                .build();

        when(catalogRepository.findByFeatureKey("platform.audit.export"))
                .thenReturn(Optional.of(structuredFeature));

        // Valid
        FeatureValidationResultDto valid = catalogService.validateFeatureConfiguration(
                "platform.audit.export", "{\"retentionDays\": 180, \"format\": \"JSON\"}"
        );
        assertThat(valid.isValid()).isTrue();

        // Invalid: retentionDays is not integer
        FeatureValidationResultDto invalid = catalogService.validateFeatureConfiguration(
                "platform.audit.export", "{\"retentionDays\": \"two_months\", \"format\": \"JSON\"}"
        );
        assertThat(invalid.isValid()).isFalse();
        assertThat(invalid.getErrors()).anyMatch(e -> e.contains("Field 'retentionDays' must be an integer"));
    }

    @Test
    @DisplayName("Should run diagnostics and detect circular dependencies, missing dependencies and missing metrics")
    void testRunDiagnostics() {
        FeatureCatalogEntryEntity featA = FeatureCatalogEntryEntity.builder()
                .featureKey("feat.a")
                .category(FeatureCategory.CANDIDATE_SERVICES)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .audience(FeatureAudience.INDIVIDUAL_USER)
                .dependenciesJson("[\"feat.b\"]")
                .usageMetricKey("missing.metric.key")
                .build();

        FeatureCatalogEntryEntity featB = FeatureCatalogEntryEntity.builder()
                .featureKey("feat.b")
                .category(FeatureCategory.CANDIDATE_SERVICES)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .audience(FeatureAudience.INDIVIDUAL_USER)
                .dependenciesJson("[\"feat.a\", \"non.existent.feat\"]")
                .build();

        when(catalogRepository.findAll()).thenReturn(List.of(featA, featB));
        when(usageMetricRepository.findAll()).thenReturn(List.of(
                UsageMetricEntity.builder().metricKey("valid.metric").build()
        ));

        RegistryDiagnosticsDto diag = catalogService.runDiagnostics();

        assertThat(diag.isHealthy()).isFalse();
        assertThat(diag.getMissingDependencies()).anyMatch(m -> m.contains("non.existent.feat"));
        assertThat(diag.getCircularDependencies()).anyMatch(c -> c.contains("feat.a") && c.contains("feat.b"));
        assertThat(diag.getMissingMetrics()).anyMatch(m -> m.contains("missing.metric.key"));
    }

    @Test
    @DisplayName("Should list and retrieve usage metrics definitions")
    void testListAndGetUsageMetrics() {
        UsageMetricEntity metric = UsageMetricEntity.builder()
                .id(1L)
                .metricKey("candidate.applications.active_concurrent")
                .displayName("Active Concurrent Applications")
                .measurementUnit("applications")
                .build();

        when(usageMetricRepository.findAll()).thenReturn(List.of(metric));
        when(usageMetricRepository.findByMetricKey("candidate.applications.active_concurrent"))
                .thenReturn(Optional.of(metric));

        List<UsageMetricDefinitionDto> metrics = catalogService.listUsageMetrics();
        assertThat(metrics).hasSize(1);
        assertThat(metrics.get(0).getMetricKey()).isEqualTo("candidate.applications.active_concurrent");

        UsageMetricDefinitionDto single = catalogService.getUsageMetric("candidate.applications.active_concurrent");
        assertThat(single.getDisplayName()).isEqualTo("Active Concurrent Applications");
    }
}
