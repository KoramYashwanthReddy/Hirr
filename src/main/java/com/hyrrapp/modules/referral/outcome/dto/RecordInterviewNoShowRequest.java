package com.hyrrapp.modules.referral.outcome.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecordInterviewNoShowRequest {

    @NotNull(message = "interviewId is required")
    private Long interviewId;

    @Size(max = 255)
    private String evidenceReference;

    @Size(max = 2000)
    private String notes;

    @Size(max = 128)
    private String idempotencyKey;
}

