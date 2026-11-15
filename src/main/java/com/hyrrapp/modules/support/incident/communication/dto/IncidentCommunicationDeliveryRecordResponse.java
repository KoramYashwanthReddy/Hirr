package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentCommunicationDeliveryRecordResponse {

    private Long id;
    private Long communicationId;
    private String communicationReference;
    private String deliveryChannel;
    private String recipientType;
    private String recipientTarget;
    private String deliveryStatus;
    private Integer attemptCount;
    private String providerMessageId;
    private String providerResponseCode;
    private String errorMessage;
    private LocalDateTime deliveredAt;
    private LocalDateTime createdAt;
}

