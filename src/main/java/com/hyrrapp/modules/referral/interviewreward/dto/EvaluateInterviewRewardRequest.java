package com.hyrrapp.modules.referral.interviewreward.dto;

import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardMilestone;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateInterviewRewardRequest {

    @NotNull(message = "interviewId is required")
    private Long interviewId;

    @NotNull(message = "qualifyingMilestone is required")
    private InterviewRewardMilestone qualifyingMilestone;

    private String sourceEventId;

    private String correlationId;

    private String idempotencyKey;
}

