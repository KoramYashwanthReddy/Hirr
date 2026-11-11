package com.hyrrapp.modules.fraudgovernance.dto;

import com.hyrrapp.modules.fraudgovernance.model.RuleCategory;
import com.hyrrapp.modules.fraudgovernance.model.RuleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudRuleDefinitionDto {
    private Long id;
    private String ruleCode;
    private String ruleName;
    private String description;
    private RuleCategory category;
    private String sourceModule;
    private String ownerTeam;
    private Boolean platformWide;
    private Long companyId;
    private Long currentActiveVersionId;
    private Integer currentActiveVersionNumber;
    private RuleStatus status;
    private int totalVersions;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

