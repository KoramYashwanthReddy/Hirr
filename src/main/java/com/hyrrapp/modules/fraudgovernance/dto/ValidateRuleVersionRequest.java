package com.hyrrapp.modules.fraudgovernance.dto;

import com.hyrrapp.modules.fraudgovernance.model.ValidationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidateRuleVersionRequest {

    @Builder.Default
    private ValidationType validationType = ValidationType.STRUCTURAL;

    @Builder.Default
    private String datasetScope = "HISTORICAL_30D";

    private String proposedConfigJson;
}

