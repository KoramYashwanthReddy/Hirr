package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entitlement.EntitlementCategory;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateEntitlementDefinitionRequest {

    @NotBlank(message = "Feature code is required")
    private String featureCode;

    @NotBlank(message = "Feature name is required")
    private String featureName;

    private String description;

    @NotNull(message = "Category is required")
    private EntitlementCategory category;

    @NotNull(message = "Value type is required")
    private EntitlementValueType valueType;

    private Boolean defaultBoolean;
    private Long defaultNumeric;

    @Builder.Default
    private Boolean isActive = true;
}
