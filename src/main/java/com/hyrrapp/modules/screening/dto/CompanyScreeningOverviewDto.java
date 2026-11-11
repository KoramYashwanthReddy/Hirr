package com.hyrrapp.modules.screening.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyScreeningOverviewDto {

    private Long companyId;
    private long totalScreeningsCount;
    private long clearScreeningsCount;
    private long reviewRecommendedCount;
    private long elevatedConcernCount;
    private long disposableEmailCount;
    private long unverifiedAccountCount;

    @Builder.Default
    private Map<String, Long> classificationDistribution = new HashMap<>();
}

