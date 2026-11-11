package com.hyrrapp.modules.duplicate.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DuplicateFindingDto {

    private Long id;
    private Long caseId;
    private Long matchId;
    private String reasonCode;
    private String evidenceCategory;
    private String evidenceReference;
    private String matchingMethod;
    private String explanation;
    private Double confidenceContribution;
    private String algorithmVersion;
    private LocalDateTime detectionTimestamp;
}

