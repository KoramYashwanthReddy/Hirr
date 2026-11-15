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
public class ConfigurationVersionDetailDto {
    private Long id;
    private String versionId;
    private String configId;
    private int versionNumber;
    private String schemaVersion;
    private String configurationPayload;
    private String lifecycleState;
    private String changeSummary;
    private String diffSummary;
    private String publishedBy;
    private LocalDateTime publishedAt;
    private Integer previousVersionNumber;
}

