package com.hyrrapp.common.incident.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentNotificationDto {
    private Long id;
    private String notificationId;
    private String incidentReference;
    private String decisionType;
    private String rationale;
    private String recipientCategory;
    private String approvalStatus;
    private String decisionOwner;
    private String approvedBy;
    private Instant approvedAt;
    private String deliveryChannel;
    private String deliveryStatus;
    private Instant createdAt;
}

