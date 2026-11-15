package com.hyrrapp.modules.support.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationTemplateVersionDto {
    private String versionId;
    private String templateId;
    private Integer versionNumber;
    private String subjectTemplate;
    private String titleTemplate;
    private String bodyTemplate;
    private List<String> variableSchema;
    private String status;
    private String publishedBy;
    private Instant publishedAt;
}

