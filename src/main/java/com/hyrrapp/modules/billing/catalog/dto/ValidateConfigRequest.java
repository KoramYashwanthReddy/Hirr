package com.hyrrapp.modules.billing.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ValidateConfigRequest {
    @NotBlank(message = "Feature key is required")
    private String featureKey;

    private String configJson;
}

