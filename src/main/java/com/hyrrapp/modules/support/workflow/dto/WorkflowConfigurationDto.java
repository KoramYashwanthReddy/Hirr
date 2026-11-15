package com.hyrrapp.modules.support.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowConfigurationDto {
    private Long id;
    private String configId;
    private String configType;
    private String name;
    private String description;
    private String scopeType;
    private String scopeId;
    private int currentPublishedVersion;
    private int draftRevision;
    private String lifecycleState;
    private String schemaVersion;
    private String draftPayload;
    private LocalDateTime lastValidatedAt;
    private String lastValidatedBy;
    private String validationErrors;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;
}

