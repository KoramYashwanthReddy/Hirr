package com.hyrrapp.modules.integration.versioning;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.versioning.dto.VersionComparisonResultDto;
import com.hyrrapp.modules.integration.versioning.model.ChangeClassification;
import com.hyrrapp.modules.integration.versioning.model.DiffChangeType;
import com.hyrrapp.modules.integration.versioning.service.IntegrationRiskAssessmentService;
import com.hyrrapp.modules.integration.versioning.service.IntegrationVersionComparisonService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IntegrationVersionComparisonServiceTest {

    @Mock
    private IntegrationEnvironmentService environmentService;

    @Mock
    private IntegrationEnvironmentConfigRepository configRepository;

    @Mock
    private IntegrationInstanceRepository instanceRepository;

    @Spy
    private IntegrationRiskAssessmentService riskAssessmentService = new IntegrationRiskAssessmentService();

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private IntegrationVersionComparisonService comparisonService;

    private UserPrincipal principal;
    private IntegrationEnvironment devEnv;
    private IntegrationInstance instance;
    private IntegrationEnvironmentConfig sourceConfig;
    private IntegrationEnvironmentConfig targetConfig;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.COMPANY_OWNER)
                .build();

        devEnv = IntegrationEnvironment.builder()
                .id(10L)
                .envKey("development")
                .name("Development")
                .environmentType(EnvironmentType.DEVELOPMENT)
                .isProduction(false)
                .build();

        instance = IntegrationInstance.builder()
                .id(50L)
                .name("Primary GitHub")
                .providerId("github")
                .build();

        sourceConfig = IntegrationEnvironmentConfig.builder()
                .id(101L)
                .environmentId(10L)
                .instanceId(50L)
                .configVersion(1)
                .configData("{\"org\":\"acme\",\"client_secret\":\"super-secret-123\",\"poll_interval\":30}")
                .credentialReference("vault:gh:v1")
                .build();

        targetConfig = IntegrationEnvironmentConfig.builder()
                .id(102L)
                .environmentId(10L)
                .instanceId(50L)
                .configVersion(2)
                .configData("{\"org\":\"acme-corp\",\"client_secret\":\"super-secret-456\",\"webhook_events\":[\"push\"]}")
                .credentialReference("vault:gh:v2")
                .build();
    }

    @Test
    @DisplayName("compareVersions: Detects field additions, modifications, removals, and credential reference changes")
    void compareVersions_detectsDifferences() {
        when(configRepository.findById(101L)).thenReturn(Optional.of(sourceConfig));
        when(configRepository.findById(102L)).thenReturn(Optional.of(targetConfig));
        when(environmentService.findAndAuthorize(principal, 10L)).thenReturn(devEnv);
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));

        VersionComparisonResultDto result = comparisonService.compareVersions(principal, 101L, 102L);

        assertThat(result.getSourceVersion()).isEqualTo(1);
        assertThat(result.getTargetVersion()).isEqualTo(2);
        assertThat(result.getOverallClassification()).isEqualTo(ChangeClassification.BREAKING); // poll_interval was removed
        assertThat(result.getDifferences()).isNotEmpty();

        // Check secret masking
        assertThat(result.getSanitizedSourceData().get("client_secret")).isEqualTo("********");
        assertThat(result.getSanitizedTargetData().get("client_secret")).isEqualTo("********");

        // Check field diffs
        assertThat(result.getDifferences()).anyMatch(d -> d.getFieldPath().equals("org") && d.getChangeType() == DiffChangeType.MODIFIED);
        assertThat(result.getDifferences()).anyMatch(d -> d.getFieldPath().equals("poll_interval") && d.getChangeType() == DiffChangeType.REMOVED);
        assertThat(result.getDifferences()).anyMatch(d -> d.getFieldPath().equals("webhook_events") && d.getChangeType() == DiffChangeType.ADDED);
        assertThat(result.getDifferences()).anyMatch(d -> d.getFieldPath().equals("credentialReference") && d.getChangeType() == DiffChangeType.MODIFIED);
    }

    @Test
    @DisplayName("computeFieldDifferences: Deterministic comparison handles empty and identical maps cleanly")
    void computeFieldDifferences_identicalMaps() {
        Map<String, Object> map = Map.of("key1", "val1", "key2", 42);
        var diffs = comparisonService.computeFieldDifferences(map, map);
        assertThat(diffs).isEmpty();
    }
}
