package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.TargetingEffect;
import com.hyrrapp.modules.featureflag.entity.TargetingRuleStatus;
import com.hyrrapp.modules.featureflag.entity.TargetingSubjectType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTargetingRuleRequest {

    @NotBlank(message = "Rule name is required")
    @Size(max = 150, message = "Rule name must not exceed 150 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @NotNull(message = "Targeting subject type is required")
    private TargetingSubjectType subjectType;

    /**
     * ID or key reference (e.g. companyId, userId, role name).
     * Optional only when subjectType == ALL_ELIGIBLE_USERS.
     */
    private String subjectReference;

    @NotNull(message = "Targeting effect is required (INCLUDE or EXCLUDE)")
    private TargetingEffect effect;

    private Integer priority;

    private TargetingRuleStatus status;

    private String conditionsJson;
}
