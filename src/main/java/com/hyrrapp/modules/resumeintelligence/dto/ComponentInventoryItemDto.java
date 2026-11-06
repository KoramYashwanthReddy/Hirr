package com.hyrrapp.modules.resumeintelligence.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.resumeintelligence.model.ComponentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ComponentInventoryItemDto {
    private String id;
    private String componentName;
    private String category;
    private ComponentStatus status;
    private String filePath;
    private String responsibility;
    private List<String> dependencies;
    private List<String> publicInterfaces;
    private List<String> databaseDependencies;
    private String securityRequirements;
    private String knownLimitations;
    private String integrationOpportunities;
    private String requiredChanges;
    private String verificationEvidence;
}

