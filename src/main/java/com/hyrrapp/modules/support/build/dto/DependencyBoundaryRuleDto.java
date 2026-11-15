package com.hyrrapp.modules.support.build.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DependencyBoundaryRuleDto {
    private String ruleId;
    private String name;
    private String severity;
    private String description;
    private String enforcement;
    private String status;
}

