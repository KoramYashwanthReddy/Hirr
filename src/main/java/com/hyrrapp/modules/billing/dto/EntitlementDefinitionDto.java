package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entitlement.EntitlementCategory;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EntitlementDefinitionDto {

    private Long id;
    private String featureCode;
    private String featureName;
    private String description;
    private EntitlementCategory category;
    private EntitlementValueType valueType;
    private Boolean defaultBoolean;
    private Long defaultNumeric;
    private Boolean isActive;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
