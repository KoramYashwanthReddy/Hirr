package com.hyrrapp.common.orchestration.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerPromotionRequest {

    @NotBlank(message = "artifactId is required")
    private String artifactId;

    @NotBlank(message = "imageDigest is required")
    private String imageDigest;

    @NotBlank(message = "sourceEnvironment is required")
    private String sourceEnvironment;

    @NotBlank(message = "targetEnvironment is required")
    private String targetEnvironment;

    private String promotionStrategy;
}

