package com.hyrrapp.common.event.catalog;

import lombok.Builder;
import lombok.Value;

import java.util.List;

/**
 * Metadata descriptor representing a registered domain event in HirrApp's canonical event catalog.
 */
@Value
@Builder
public class DomainEventDescriptor {
    String eventCode;
    String eventName;
    String eventType;
    String schemaVersion;
    String producer;
    List<String> consumers;
    String topic;
    String messageKeyPattern;
    String aggregateType;
    Class<?> payloadClass;
    String compatibilityPolicy;
    DataSensitivity dataSensitivity;
    String retentionPolicy;
    EventContractStatus status;
    String owner;
    String description;
}
