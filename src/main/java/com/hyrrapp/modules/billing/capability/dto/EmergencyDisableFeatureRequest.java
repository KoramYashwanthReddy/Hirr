package com.hyrrapp.modules.billing.capability.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmergencyDisableFeatureRequest {

    @NotBlank(message = "Feature key is required")
    private String featureKey;

    @NotBlank(message = "Reason is required")
    private String reason;
}
