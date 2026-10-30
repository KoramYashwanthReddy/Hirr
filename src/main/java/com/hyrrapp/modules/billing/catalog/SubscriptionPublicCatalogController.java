package com.hyrrapp.modules.billing.catalog;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.catalog.dto.FeatureCatalogDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/subscription/catalog")
@RequiredArgsConstructor
public class SubscriptionPublicCatalogController {

    private final SubscriptionFeatureCatalogService catalogService;

    @GetMapping("/features")
    public ResponseEntity<ApiResponse<List<FeatureCatalogDto>>> listActiveFeatures(
            @RequestParam(required = false) FeatureCategory category,
            @RequestParam(required = false) FeatureAudience audience
    ) {
        List<FeatureCatalogDto> features = catalogService.listFeatures(
                category,
                audience,
                null,
                FeatureStatus.ACTIVE,
                null
        );
        return ResponseEntity.ok(ApiResponse.success("Available subscription features retrieved", features));
    }

    @GetMapping("/features/{featureKey}")
    public ResponseEntity<ApiResponse<FeatureCatalogDto>> getFeature(@PathVariable String featureKey) {
        FeatureCatalogDto feature = catalogService.getFeatureByKey(featureKey);
        return ResponseEntity.ok(ApiResponse.success("Feature retrieved", feature));
    }
}

