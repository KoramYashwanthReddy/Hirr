package com.hyrrapp.modules.support.analytics.executive.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanySupportHealthDto {

    private String companyId;
    private String companyName;
    private long totalTickets;
    private long activeTickets;
    private long resolvedTickets;
    private Double slaComplianceRate;
    private Double csatAverage;
    private String healthStatus; // HEALTHY, ATTENTION_REQUIRED, CRITICAL
}

