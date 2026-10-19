package com.hyrrapp.modules.billing.capability.dto;

import com.hyrrapp.modules.billing.capability.FeatureDependencyType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureDependencyDto {

    private Long id;
    private String featureCode;
    private String dependsOnFeatureCode;
    private FeatureDependencyType dependencyType;
    private Boolean isActive;
    private LocalDateTime createdAt;
}
