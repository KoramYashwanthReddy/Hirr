package com.hyrrapp.modules.billing.dto.contract;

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
public class RecruitmentEntitlementEvaluationContractDto {

    private Long companyId;
    private String planId;
    private Integer planVersion;
    private Integer catalogVersion;
    private String subscriptionStatus;
    private boolean isEntitled;

    @Builder.Default
    private Map<String, FeatureEntitlementDetailDto> entitlements = new LinkedHashMap<>();

    @Builder.Default
    private Instant evaluatedAt = Instant.now();
}

