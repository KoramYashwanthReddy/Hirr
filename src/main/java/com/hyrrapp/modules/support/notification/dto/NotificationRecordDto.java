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
public class NotificationRecordDto {
    private String recordId;
    private Long recipientId;
    private String recipientEmail;
    private Long companyId;
    private String category;
    private String eventType;
    private String templateId;
    private Integer templateVersion;
    private String title;
    private String content;
    private String renderedSubject;
    private Instant readAt;
    private Boolean isRead;
    private String status;
    private String suppressionReason;
    private String correlationId;
    private Instant createdAt;
    private List<NotificationDeliveryDto> deliveries;
}

