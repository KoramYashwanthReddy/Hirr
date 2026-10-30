package com.hyrrapp.modules.recruitment.talentpool.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CohortExecutionResultResponse {

    private Long cohortId;
    private String cohortName;
    private String cohortType;
    private int matchedCount;
    private List<CandidateRediscoveryResultDto> candidates;
    private LocalDateTime executedAt;
}

