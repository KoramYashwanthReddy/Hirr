package com.hyrrapp.search.governance.config;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.ranking.config.SearchRankingConfigurationService;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Comprehensive automated verification test suite for HUSP Module 57:
 * Search Configuration and Relevance Governance.
 */
@ExtendWith(MockitoExtension.class)
class SearchConfigurationAndRelevanceGovernanceTest {

    @Mock
    private SearchRankingConfigurationService rankingConfigService;

    @Mock
    private ObjectProvider<SearchCacheService> cacheServiceProvider;

    @Mock
    private SearchCacheService cacheService;

    private SearchConfigurationGovernanceService governanceService;
    private SearchConfigurationGovernanceAdminController adminController;

    @BeforeEach
    void setUp() {
        lenient().when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        governanceService = new SearchConfigurationGovernanceService(rankingConfigService, cacheServiceProvider);
        governanceService.initialize();
        adminController = new SearchConfigurationGovernanceAdminController(governanceService);
    }

    @Test
    @DisplayName("TC-57-01: Canonical Configuration Catalog Inventory")
    void testCatalogInventory() {
        List<SearchConfigItemDto> catalog = governanceService.getCatalog();

        assertThat(catalog).isNotNull();
        assertThat(catalog).isNotEmpty();

        assertThat(catalog).extracting(SearchConfigItemDto::getKey).contains(
                "search.query.default-page-size",
                "search.query.max-page-size",
                "search.query.max-query-length",
                "search.capacity.max-concurrent-searches",
                "search.reliability.timeout-ms",
                "search.feature.candidate-ranking-enabled",
                "search.relevance.candidate-weight"
        );
    }

    @Test
    @DisplayName("TC-57-02: Active Centralized Snapshot Retrieval Baseline")
    void testActiveSnapshotBaseline() {
        SearchCentralizedConfigSnapshot snapshot = governanceService.getActiveSnapshot();

        assertThat(snapshot).isNotNull();
        assertThat(snapshot.getVersion()).isEqualTo(1L);
        assertThat(snapshot.getDefaultPageSize()).isEqualTo(20);
        assertThat(snapshot.getMaxPageSize()).isEqualTo(50);
        assertThat(snapshot.getMaxQueryLength()).isEqualTo(200);
        assertThat(snapshot.getMaxConcurrentSearches()).isEqualTo(100);
        assertThat(snapshot.getSearchTimeoutMs()).isEqualTo(2000L);
    }

    @Test
    @DisplayName("TC-57-03: Pre-activation Validation of Valid Configuration Update")
    void testPreActivationValidationValid() {
        UpdateSearchConfigRequest request = UpdateSearchConfigRequest.builder()
                .defaultPageSize(25)
                .maxPageSize(60)
                .maxQueryLength(250)
                .maxConcurrentSearches(150)
                .searchTimeoutMs(3000L)
                .maxRetryAttempts(2)
                .relevanceWeightUpdates(Map.of("candidateProfileScoreWeight", 0.45))
                .build();

        SearchConfigValidationResult result = governanceService.validateConfiguration(request);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getValidationErrors()).isEmpty();
    }

    @Test
    @DisplayName("TC-57-04: Pre-activation Rejection of Out-of-Bounds Page Sizes")
    void testPreActivationRejectionOutOfBounds() {
        // defaultPageSize exceeds maxPageSize
        UpdateSearchConfigRequest request = UpdateSearchConfigRequest.builder()
                .defaultPageSize(60)
                .maxPageSize(40)
                .build();

        SearchConfigValidationResult result = governanceService.validateConfiguration(request);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getValidationErrors()).anyMatch(e -> e.contains("cannot exceed maxPageSize"));
    }

    @Test
    @DisplayName("TC-57-05: Pre-activation Rejection of Invalid Relevance Weights")
    void testPreActivationRejectionInvalidWeights() {
        // Negative weight
        UpdateSearchConfigRequest request = UpdateSearchConfigRequest.builder()
                .relevanceWeightUpdates(Map.of("candidateProfileScoreWeight", -0.5))
                .build();

        SearchConfigValidationResult result = governanceService.validateConfiguration(request);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getValidationErrors()).anyMatch(e -> e.contains("must be a finite number between 0.0 and 10.0"));
    }

    @Test
    @DisplayName("TC-57-06: Invariant Protection: Invalid Update Preserves Current Configuration Untouched")
    void testInvariantProtectionOnInvalidUpdate() {
        SearchCentralizedConfigSnapshot before = governanceService.getActiveSnapshot();

        UpdateSearchConfigRequest invalidRequest = UpdateSearchConfigRequest.builder()
                .defaultPageSize(500) // Illegal page size
                .build();

        assertThatThrownBy(() -> governanceService.updateConfiguration(invalidRequest, "tester@hyrrapp.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid configuration update");

        SearchCentralizedConfigSnapshot after = governanceService.getActiveSnapshot();
        assertThat(after.getVersion()).isEqualTo(before.getVersion());
        assertThat(after.getDefaultPageSize()).isEqualTo(before.getDefaultPageSize());
    }

    @Test
    @DisplayName("TC-57-07: Atomic Configuration Activation and Version Incrementation")
    void testAtomicConfigurationActivation() {
        UpdateSearchConfigRequest request = UpdateSearchConfigRequest.builder()
                .defaultPageSize(30)
                .maxPageSize(70)
                .changeReason("Increased default page size for recruiter talent table")
                .featureFlagUpdates(Map.of("candidate-ranking-enabled", true))
                .build();

        SearchCentralizedConfigSnapshot updated = governanceService.updateConfiguration(request, "lead-architect@hyrrapp.com");

        assertThat(updated.getVersion()).isEqualTo(2L);
        assertThat(updated.getDefaultPageSize()).isEqualTo(30);
        assertThat(updated.getMaxPageSize()).isEqualTo(70);
        assertThat(updated.getActivatedBy()).isEqualTo("lead-architect@hyrrapp.com");

        // Verify cache clear was triggered
        verify(cacheService, times(1)).clearAll();
    }

    @Test
    @DisplayName("TC-57-08: Controlled Configuration Rollback")
    void testControlledConfigurationRollback() {
        // 1. Apply an update to reach version 2
        UpdateSearchConfigRequest request = UpdateSearchConfigRequest.builder()
                .defaultPageSize(35)
                .changeReason("Test update to version 2")
                .build();
        governanceService.updateConfiguration(request, "admin@hyrrapp.com");

        assertThat(governanceService.getActiveSnapshot().getVersion()).isEqualTo(2L);
        assertThat(governanceService.getActiveSnapshot().getDefaultPageSize()).isEqualTo(35);

        // 2. Roll back to version 1
        SearchCentralizedConfigSnapshot rolledBack = governanceService.rollbackConfiguration(1L, "admin@hyrrapp.com");

        assertThat(rolledBack.getVersion()).isEqualTo(3L); // Incremented version tracking the rollback action
        assertThat(rolledBack.getDefaultPageSize()).isEqualTo(20); // Restored baseline defaultPageSize
        assertThat(rolledBack.getActivationReason()).contains("Rollback to version 1");

        // Verify cache was cleared upon rollback
        verify(cacheService, times(2)).clearAll();
    }

    @Test
    @DisplayName("TC-57-09: Audit Version History Traceability")
    void testVersionHistoryTraceability() {
        UpdateSearchConfigRequest req = UpdateSearchConfigRequest.builder()
                .searchTimeoutMs(2500L)
                .changeReason("Adjusted timeout for complex faceted filters")
                .build();
        governanceService.updateConfiguration(req, "ops@hyrrapp.com");

        List<SearchConfigVersionRecord> history = governanceService.getVersionHistory();
        assertThat(history).hasSize(2);

        SearchConfigVersionRecord latest = history.get(1);
        assertThat(latest.getVersion()).isEqualTo(2L);
        assertThat(latest.getActorEmail()).isEqualTo("ops@hyrrapp.com");
        assertThat(latest.getChangeReason()).contains("Adjusted timeout");
    }

    @Test
    @DisplayName("TC-57-10: Admin Controller Endpoints Integration")
    void testAdminControllerEndpoints() {
        SearchPrincipal adminPrincipal = SearchPrincipal.of(1L, "superadmin@hyrrapp.com", "SUPERADMIN", null);

        ResponseEntity<ApiResponse<List<SearchConfigItemDto>>> catalogResp = adminController.getCatalog();
        assertThat(catalogResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(catalogResp.getBody().getData()).isNotEmpty();

        ResponseEntity<ApiResponse<SearchCentralizedConfigSnapshot>> activeResp = adminController.getActiveSnapshot();
        assertThat(activeResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(activeResp.getBody().getData().getVersion()).isEqualTo(1L);

        UpdateSearchConfigRequest updateReq = UpdateSearchConfigRequest.builder()
                .maxQueryLength(300)
                .build();
        ResponseEntity<ApiResponse<SearchCentralizedConfigSnapshot>> updateResp = adminController.updateConfiguration(adminPrincipal, updateReq);
        assertThat(updateResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updateResp.getBody().getData().getMaxQueryLength()).isEqualTo(300);
    }

    @Test
    @DisplayName("TC-57-11: Multi-Tenant Safety: Centralized Platform-Managed Scope")
    void testMultiTenantSafety() {
        // Assert that tenant identities cannot be attached to global search configuration
        SearchCentralizedConfigSnapshot snapshot = governanceService.getActiveSnapshot();
        assertThat(snapshot.toString()).doesNotContain("tenantId");
        assertThat(snapshot.toString()).doesNotContain("companyId");
    }

    @Test
    @DisplayName("TC-57-12: Zero Secret Exposure in Configuration Catalog & DTOs")
    void testZeroSecretExposure() {
        List<SearchConfigItemDto> catalog = governanceService.getCatalog();
        for (SearchConfigItemDto item : catalog) {
            assertThat(item.getKey().toLowerCase()).doesNotContain("password");
            assertThat(item.getKey().toLowerCase()).doesNotContain("secret");
            assertThat(item.getKey().toLowerCase()).doesNotContain("key");
        }

        SearchCentralizedConfigSnapshot snapshot = governanceService.getActiveSnapshot();
        String snapshotStr = snapshot.toString().toLowerCase();
        assertThat(snapshotStr).doesNotContain("password");
        assertThat(snapshotStr).doesNotContain("secret");
        assertThat(snapshotStr).doesNotContain("token");
    }
}
