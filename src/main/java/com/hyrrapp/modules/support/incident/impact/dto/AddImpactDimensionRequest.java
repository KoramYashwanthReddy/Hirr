package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddImpactDimensionRequest {

    @NotBlank(message = "Dimension type is required")
    private String dimensionType; // PLATFORM_CAPABILITY, CUSTOMER_SEGMENT, BUSINESS_FUNCTION, SERVICE_DEGRADATION, GEOGRAPHIC_REGION

    @NotBlank(message = "Scope name is required")
    private String scopeName;

    @NotBlank(message = "Impact level is required")
    @Builder.Default
    private String impactLevel = "PROBABLE"; // CONFIRMED, PROBABLE, POTENTIAL, UNKNOWN

    private String description;

    @Builder.Default
    private String severityImpact = "MODERATE";
}

