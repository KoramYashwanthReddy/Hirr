package com.hyrrapp.modules.billing.risk.dto;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskCaseDetailDto {

    private RiskCaseDto caseDetails;
    private RiskAssessmentResultDto assessment;
    @Builder.Default
    private List<RiskCaseEventDto> timeline = new ArrayList<>();
}
