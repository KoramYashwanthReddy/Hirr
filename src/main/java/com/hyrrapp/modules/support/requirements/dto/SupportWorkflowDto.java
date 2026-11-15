package com.hyrrapp.modules.support.requirements.dto;

import com.hyrrapp.modules.support.requirements.entity.WorkflowCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportWorkflowDto {
    private String workflowId;
    private String title;
    private WorkflowCategory category;
    private String participatingRoles;
    private String preconditions;
    private String steps;
    private String businessRules;
    private String requiredPermissions;
    private String expectedOutcomes;
    private String errorPaths;
    private String relatedModules;
    private LocalDateTime createdAt;
}

