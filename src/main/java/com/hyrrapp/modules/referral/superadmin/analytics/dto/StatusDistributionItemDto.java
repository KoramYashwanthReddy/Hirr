package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Breakdown item for status distribution charts.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StatusDistributionItemDto {

    private String statusCode;
    private String displayName;
    private long count;
    private double percentage;
}

