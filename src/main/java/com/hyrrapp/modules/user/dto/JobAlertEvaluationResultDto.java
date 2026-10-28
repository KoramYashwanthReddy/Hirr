package com.hyrrapp.modules.user.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobAlertEvaluationResultDto {
    private Long alertId;
    private int jobsEvaluated;
    private int newMatchesDelivered;
    private List<Long> matchingJobIds;
    private LocalDateTime evaluatedAt;
}
