package com.hyrrapp.modules.screening.dto;

import com.hyrrapp.modules.screening.model.EvidenceCategory;
import com.hyrrapp.modules.screening.model.ScreeningConfidence;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScreeningFindingDto {

    private Long id;
    private Long caseId;
    private Long companyId;
    private String reasonCode;
    private EvidenceCategory evidenceCategory;
    private String evidenceReference;
    private ScreeningConfidence confidenceLevel;
    private String sourceReference;
    private String ruleVersion;
    private String explanation;
    private LocalDateTime detectedAt;
}

