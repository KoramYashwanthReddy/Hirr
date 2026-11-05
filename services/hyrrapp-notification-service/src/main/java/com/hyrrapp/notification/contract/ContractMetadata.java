package com.hyrrapp.notification.contract;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Module 41: Canonical metadata model describing an API or Event contract.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContractMetadata {
    private String contractId;
    private ContractType type;
    private String name;
    private String version;
    private String canonicalPathOrTopic;
    private String successor;
    private ContractLifecycleState state;
    private Instant deprecationDate;
    private Instant sunsetDate;
    private String owningService;
    private String description;
}

