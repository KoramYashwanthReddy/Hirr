package com.hyrrapp.modules.support.quality.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCriterionRequest {

    @NotBlank(message = "title is required")
    private String title;

    private String description;

    @NotBlank(message = "category is required")
    private String category; // COMMUNICATION_QUALITY, ACCURACY_OF_INFORMATION, TROUBLESHOOTING_QUALITY, POLICY_COMPLIANCE, SECURITY_PRIVACY, RESOLUTION_COMPLETENESS, DOCUMENTATION_QUALITY, PROFESSIONAL_CONDUCT

    private Boolean requiredFlag;

    private Double maxPoints;

    private String responseType; // PASS_FAIL, RATING, YES_NO_NA, POINTS, TEXT_FEEDBACK

    private Boolean criticalFailure;

    private Integer displayOrder;

    private String optionsJson;
}

