package com.hyrrapp.modules.billing.dto.tax;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxOperationalMetricsDto {

    private long totalJurisdictions;
    private long activeJurisdictions;
    private long totalRules;
    private long publishedRules;
    private long draftRules;
    private long retiredRules;
    private long totalTaxProfiles;
    private long verifiedB2BProfiles;
    private long totalCalculationsRecorded;
    private Map<String, Long> calculationsByJurisdiction;
}
