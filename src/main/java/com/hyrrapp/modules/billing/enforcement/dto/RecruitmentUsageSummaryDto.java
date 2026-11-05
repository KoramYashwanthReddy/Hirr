package com.hyrrapp.modules.billing.enforcement.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecruitmentUsageSummaryDto {

    private Long companyId;
    private String planId;
    private Integer planVersion;
    private String subscriptionStatus;
    private boolean isEntitled;

    @Builder.Default
    private Map<String, FeatureUsageDto> features = new LinkedHashMap<>();

    @Builder.Default
    private Instant evaluatedAt = Instant.now();
}

