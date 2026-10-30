package com.hyrrapp.modules.evaluation.dto;

import com.hyrrapp.modules.evaluation.entity.ScorecardStatus;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScorecardResponse {
    private Long id;
    private Long companyId;
    private String title;
    private String description;
    private InterviewRoundType roundType;
    private Integer version;
    private ScorecardStatus status;
    private Long createdByUserId;
    private Long jobId;
    private Boolean isCustom;
    private List<ScorecardCriterionDto> criteria;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

