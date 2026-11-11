package com.hyrrapp.modules.screening.dto;

import com.hyrrapp.modules.screening.model.DomainClassification;
import com.hyrrapp.modules.screening.model.ScreeningClassification;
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
public class ScreeningSummaryDto {

    private String screeningReference;
    private Long subjectId;
    private String subjectEmail;
    private String normalizedDomain;
    private DomainClassification domainClassification;
    private boolean emailVerified;
    private boolean accountActive;
    private ScreeningClassification overallClassification;
    private int findingsCount;
    private String summaryOutcome;
    private LocalDateTime screenedAt;

    @Builder.Default
    private List<ScreeningFindingDto> findings = new ArrayList<>();
}

