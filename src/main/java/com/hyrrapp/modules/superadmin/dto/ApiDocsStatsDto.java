package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiDocsStatsDto {
    private long totalEndpoints;
    private long getEndpoints;
    private long postEndpoints;
    private long protectedEndpoints;
    private double getPercentage;
    private double postPercentage;
    private double protectedPercentage;
}
