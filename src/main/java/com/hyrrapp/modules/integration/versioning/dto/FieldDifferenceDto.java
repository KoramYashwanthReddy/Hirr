package com.hyrrapp.modules.integration.versioning.dto;

import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import com.hyrrapp.modules.integration.versioning.model.DiffChangeType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FieldDifferenceDto {
    private String fieldPath;
    private DiffChangeType changeType;
    private Object oldValue;
    private Object newValue;
    private ChangeRiskLevel riskLevel;
    private String compatibilityImpact;
    private boolean sensitive;
}
