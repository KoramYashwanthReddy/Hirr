package com.hyrrapp.modules.billing.catalog;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.catalog.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/v1/superadmin/subscription/catalog", "/api/super-admin/subscription/catalog"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SubscriptionFeatureCatalogController {

    private final SubscriptionFeatureCatalogService catalogService;

    @GetMapping({"", "/features"})
    public ResponseEntity<ApiResponse<List<FeatureCatalogDto>>> listFeatures(
            @RequestParam(required = false) FeatureCategory category,
            @RequestParam(required = false) FeatureAudience audience,
            @RequestParam(required = false) FeatureClassification classification,
            @RequestParam(required = false) FeatureStatus status,
            @RequestParam(required = false) String search
    ) {
        List<FeatureCatalogDto> features = catalogService.listFeatures(
                category,
                audience,
                classification,
                status,
                search
        );
        return ResponseEntity.ok(ApiResponse.success("Feature catalog entries retrieved successfully", features));
    }

    @GetMapping("/features/{featureKey}")
    public ResponseEntity<ApiResponse<FeatureCatalogDto>> getFeatureByKey(@PathVariable String featureKey) {
        FeatureCatalogDto feature = catalogService.getFeatureByKey(featureKey);
        return ResponseEntity.ok(ApiResponse.success("Feature retrieved successfully", feature));
    }

    @PostMapping("/features")
    public ResponseEntity<ApiResponse<FeatureCatalogDto>> registerOrUpdateFeature(
            @Valid @RequestBody FeatureRegistrationRequest request
    ) {
        FeatureCatalogDto saved = catalogService.registerOrUpdateFeature(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Feature registered or updated successfully", saved));
    }

    @PatchMapping("/features/{featureKey}/status")
    public ResponseEntity<ApiResponse<FeatureCatalogDto>> updateFeatureStatus(
            @PathVariable String featureKey,
            @RequestParam FeatureStatus status
    ) {
        FeatureCatalogDto updated = catalogService.updateFeatureStatus(featureKey, status);
        return ResponseEntity.ok(ApiResponse.success("Feature status updated successfully", updated));
    }

    @DeleteMapping("/features/{featureKey}")
    public ResponseEntity<ApiResponse<Void>> deleteFeature(@PathVariable String featureKey) {
        catalogService.deleteFeature(featureKey);
        return ResponseEntity.ok(ApiResponse.success("Feature deleted successfully", null));
    }

    @PostMapping("/validate-config")
    public ResponseEntity<ApiResponse<FeatureValidationResultDto>> validateConfiguration(
            @Valid @RequestBody ValidateConfigRequest request
    ) {
        FeatureValidationResultDto result = catalogService.validateFeatureConfiguration(
                request.getFeatureKey(),
                request.getConfigJson()
        );
        return ResponseEntity.ok(ApiResponse.success("Configuration validated", result));
    }

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<List<UsageMetricDefinitionDto>>> listUsageMetrics() {
        List<UsageMetricDefinitionDto> metrics = catalogService.listUsageMetrics();
        return ResponseEntity.ok(ApiResponse.success("Usage metrics retrieved successfully", metrics));
    }

    @GetMapping("/metrics/{metricKey}")
    public ResponseEntity<ApiResponse<UsageMetricDefinitionDto>> getUsageMetric(@PathVariable String metricKey) {
        UsageMetricDefinitionDto metric = catalogService.getUsageMetric(metricKey);
        return ResponseEntity.ok(ApiResponse.success("Usage metric retrieved successfully", metric));
    }

    @GetMapping("/diagnostics")
    public ResponseEntity<ApiResponse<RegistryDiagnosticsDto>> runDiagnostics() {
        RegistryDiagnosticsDto diagnostics = catalogService.runDiagnostics();
        return ResponseEntity.ok(ApiResponse.success("Registry diagnostics completed", diagnostics));
    }
}

