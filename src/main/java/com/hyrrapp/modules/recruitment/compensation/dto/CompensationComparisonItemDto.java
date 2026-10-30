package com.hyrrapp.modules.recruitment.compensation.dto;

import com.hyrrapp.modules.recruitment.compensation.enums.CompensationSourceType;
import com.hyrrapp.modules.recruitment.compensation.enums.DataCompletenessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompensationComparisonItemDto {

    private CompensationSourceType sourceType;
    private Long sourceId;
    private String sourceLabel;
    private String title;
    private String companyName;
    private Long companyId;
    private String currency;
    private String payPeriod;
    private String workArrangement;
    private String employmentType;
    private String recordStatus;
    private DataCompletenessLevel completeness;

    @Builder.Default
    private List<CompensationComponentDto> components = new ArrayList<>();

    private NormalizedCompensationDto normalized;

    private String nonCashBenefitsSummary;
    private String conditionsSummary;
    private LocalDateTime sourceUpdatedAt;
}

