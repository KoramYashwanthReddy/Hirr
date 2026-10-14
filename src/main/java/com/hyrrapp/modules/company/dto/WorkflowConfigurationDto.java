package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkflowConfigurationDto {
    private Long id;
    private String workflowKey;
    private String name;
    private String description;
    private Integer activeVersion;
    private String status;
    private Integer selectedVersion;
    private String versionStatus;
    private String changeSummary;
    private String publishedBy;
    private LocalDateTime publishedAt;
    private List<WorkflowStageDefinitionDto> stages;
    private List<Integer> availableVersions;
}
