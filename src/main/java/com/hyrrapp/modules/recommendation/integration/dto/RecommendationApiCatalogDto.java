package com.hyrrapp.modules.recommendation.integration.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Authoritative catalog documenting all integrated recommendation REST endpoints,
 * access controls, caching policies, and tenant boundary constraints.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecommendationApiCatalogDto {

    private String apiVersion;
    private int totalEndpoints;

    @Builder.Default
    private List<RecommendationApiEndpointInfoDto> endpoints = new ArrayList<>();

    private List<String> supportedCategories;
    private List<String> cachingMechanisms;
    private String experimentPlatformStatus;
}
