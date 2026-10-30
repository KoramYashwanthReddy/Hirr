package com.hyrrapp.modules.recruitment.compensation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompensationComparisonMatrixDto {

    private String comparisonTitle;
    private Long candidateId;

    @Builder.Default
    private List<CompensationComparisonItemDto> items = new ArrayList<>();

    private boolean currenciesMatch;
    private String primaryCurrency;
    private String crossCurrencyWarning;
    private String notes;

    @Builder.Default
    private String disclaimer = "Advertised salary ranges represent employer-published guidance and do not constitute a confirmed employment offer. Calculated first-year cash estimates reflect disclosed fixed components and stated variable targets without guarantee.";
}

