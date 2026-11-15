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
public class PublishConfigurationResultDto {
    private String configId;
    private int versionNumber;
    private String versionId;
    private String lifecycleState;
    private String changeSummary;
    private String publishedBy;
    private LocalDateTime publishedAt;
    private Integer previousVersionNumber;
    private String message;
}

