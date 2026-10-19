package com.hyrrapp.modules.recommendation.integration.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecommendationApiEndpointInfoDto {

    private String method;
    private String path;
    private String category;
    private String description;
    private List<String> requiredRoles;
    private Long cacheTtlSeconds;
    private Boolean tenantIsolated;
    private Boolean experimentSupported;
}
