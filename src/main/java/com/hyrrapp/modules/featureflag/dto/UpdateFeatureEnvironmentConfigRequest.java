package com.hyrrapp.modules.featureflag.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateFeatureEnvironmentConfigRequest {

    @NotNull(message = "Enabled state must be provided")
    private Boolean enabled;
}
