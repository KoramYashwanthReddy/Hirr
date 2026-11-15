package com.hyrrapp.common.contract.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateEventContractRequest {
    @NotBlank
    private String contractId;
    @NotBlank
    private String eventCode;
    @NotBlank
    private String eventName;
    @NotBlank
    private String eventType;
    private String contractVersion;
    private String producerService;
    private String consumerServices;
    private String topicChannel;
    private String idempotencyKeyField;
    private String envelopeStandard;
    @NotBlank
    private String schemaDefinition;
    private String status;
    private String compatibilityMode;
}

