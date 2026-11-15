package com.hyrrapp.modules.support.requirements.dto;

import com.hyrrapp.modules.support.requirements.entity.RequirementCategory;
import com.hyrrapp.modules.support.requirements.entity.RequirementPriority;
import com.hyrrapp.modules.support.requirements.entity.RequirementStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRequirementDto {
    private String reqId;
    private String title;
    private String description;
    private RequirementCategory category;
    private String businessObjective;
    private RequirementPriority priority;
    private String responsibleDomain;
    private String relevantActors;
    private String preconditions;
    private String expectedBehavior;
    private String expectedOutcome;
    private String dependencies;
    private String securityConsiderations;
    private String acceptanceCriteria;
    private String verificationMethod;
    private String primaryModule;
    private String supportingModules;
    private RequirementStatus status;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

