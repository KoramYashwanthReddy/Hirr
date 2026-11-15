package com.hyrrapp.common.slo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SloDefinitionDto {
    private Long id;
    private String sloId;
    private String name;
    private String description;
    private String sliId;
    private BigDecimal targetPercentage;
    private Integer latencyThresholdMs;
    private Integer measurementWindowDays;
    private Integer evaluationFrequencySeconds;
    private String criticality;
    private String approvalStatus;
    private String approver;
    private Instant approvedAt;
    private String status;
    private Integer version;
    private Instant createdAt;
    private Instant updatedAt;
}

