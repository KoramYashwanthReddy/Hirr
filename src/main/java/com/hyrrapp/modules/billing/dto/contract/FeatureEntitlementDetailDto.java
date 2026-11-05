package com.hyrrapp.modules.billing.dto.contract;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FeatureEntitlementDetailDto {
    private boolean enabled;
    private String type;
    private Long numericLimit;
    private Boolean isUnlimited;
    private String configJson;
}

