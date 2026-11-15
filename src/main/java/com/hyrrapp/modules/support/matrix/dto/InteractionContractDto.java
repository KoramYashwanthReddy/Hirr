package com.hyrrapp.modules.support.matrix.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InteractionContractDto {
    private String contractId;
    private String name;
    private String producerService;
    private String consumerService;
    private String contractType;
    private String endpointOrTopic;
    private String authRequirement;
    private String tenantContext;
    private String failureBehavior;
    private String version;
}

