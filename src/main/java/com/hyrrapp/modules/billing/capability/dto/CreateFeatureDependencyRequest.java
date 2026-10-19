package com.hyrrapp.modules.billing.capability.dto;

import com.hyrrapp.modules.billing.capability.FeatureDependencyType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateFeatureDependencyRequest {

    @NotBlank(message = "Feature code is required")
    private String featureCode;

    @NotBlank(message = "Depends on feature code is required")
    private String dependsOnFeatureCode;

    @NotNull(message = "Dependency type is required")
    @Builder.Default
    private FeatureDependencyType dependencyType = FeatureDependencyType.REQUIRED;
}
