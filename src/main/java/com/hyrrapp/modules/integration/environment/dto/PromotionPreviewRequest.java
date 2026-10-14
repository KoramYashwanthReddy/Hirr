package com.hyrrapp.modules.integration.environment.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromotionPreviewRequest {

    @NotNull(message = "Source environment ID is required")
    private Long sourceEnvId;

    @NotNull(message = "Target environment ID is required")
    private Long targetEnvId;

    @NotNull(message = "Instance ID is required")
    private Long instanceId;
}
