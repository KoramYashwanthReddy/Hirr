package com.hyrrapp.modules.screening.dto;

import com.hyrrapp.modules.screening.model.ScreeningClassification;
import com.hyrrapp.modules.screening.model.ScreeningStatus;
import com.hyrrapp.modules.screening.model.ScreeningSubjectType;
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
public class AccountScreeningCaseDto {

    private Long id;
    private String screeningReference;
    private Long companyId;
    private ScreeningSubjectType subjectType;
    private Long subjectId;
    private String subjectEmail;
    private String normalizedDomain;
    private Long referralId;
    private ScreeningStatus screeningStatus;
    private ScreeningClassification overallClassification;
    private LocalDateTime screenedAt;
    private String ruleVersion;
    private String correlationId;
    private Integer totalFindingsCount;
    private String summaryOutcome;

    @Builder.Default
    private List<ScreeningFindingDto> findings = new ArrayList<>();
}

