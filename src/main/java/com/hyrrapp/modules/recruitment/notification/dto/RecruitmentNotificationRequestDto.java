package com.hyrrapp.modules.recruitment.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentNotificationRequestDto {
    private Long recipientUserId;
    private String recipientEmail;
    private Long tenantId;
    private String notificationType;
    private String title;
    private String message;
    @Builder.Default
    private String channel = "BOTH";
    private String relatedResourceType;
    private Long relatedResourceId;
    @Builder.Default
    private boolean isMandatory = false;
    private String idempotencyKey;
    private String correlationId;
    private Map<String, Object> metadata;
}

