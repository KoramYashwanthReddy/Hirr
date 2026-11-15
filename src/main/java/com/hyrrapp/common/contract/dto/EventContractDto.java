package com.hyrrapp.common.contract.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventContractDto {
    private String contractId;
    private String eventCode;
    private String eventName;
    private String eventType;
    private String contractVersion;
    private String producerService;
    private String consumerServices;
    private String topicChannel;
    private String idempotencyKeyField;
    private String envelopeStandard;
    private String schemaDefinition;
    private String status;
    private String compatibilityMode;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}

