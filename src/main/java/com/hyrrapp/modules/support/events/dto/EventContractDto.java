package com.hyrrapp.modules.support.events.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventContractDto {
    private String eventCode;
    private String eventName;
    private String eventType;
    private String schemaVersion;
    private String owningDomain;
    private String producer;
    private List<String> consumers;
    private String topic;
    private String aggregateType;
    private String payloadClass;
    private String dataSensitivity;
    private String lifecycleStatus;
    private String deliveryRequirement;
    private String compatibilityPolicy;
    private String description;
}

