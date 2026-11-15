package com.hyrrapp.modules.support.sla.compliance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaQueueComplianceDto {

    private String queueId;
    private String queueName;
    private long totalEvaluated;
    private long metCount;
    private long breachedCount;
    private double complianceRate;
}

