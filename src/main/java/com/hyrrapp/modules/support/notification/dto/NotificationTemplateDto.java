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
public class NotificationTemplateDto {
    private String templateId;
    private String templateKey;
    private String name;
    private String category;
    private String channel;
    private String subjectTemplate;
    private String titleTemplate;
    private String bodyTemplate;
    private String status;
    private Integer version;
    private List<String> variableSchema;
    private Long companyId;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
    private List<NotificationTemplateVersionDto> versions;
}

