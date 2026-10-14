package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StageSubmissionResponse {

    private String stageKey;
    private String stageName;
    private String status;
    private LocalDateTime submittedAt;
    private String submissionNotes;
    private boolean autoApproved;
    private String message;
    private String nextEligibleStageKey;
}
