package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.TargetingEffect;
import com.hyrrapp.modules.featureflag.entity.TargetingRuleStatus;
import com.hyrrapp.modules.featureflag.entity.TargetingSubjectType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TargetingRuleResponse {

    private Long id;
    private Long featureFlagId;
    private String featureFlagKey;
    private String featureFlagName;
    private Long environmentId;
    private String environmentKey;
    private String environmentName;
    private String name;
    private String description;
    private TargetingSubjectType subjectType;
    private String subjectReference;
    private String subjectDisplayName;
    private TargetingEffect effect;
    private TargetingRuleStatus status;
    private Integer priority;
    private String conditionsJson;
    private Long version;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime archivedAt;
}
