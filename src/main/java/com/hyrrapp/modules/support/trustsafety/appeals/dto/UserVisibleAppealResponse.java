package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserVisibleAppealResponse {

    private String appealReference;
    private String enforcementReference;
    private String appealCategory;
    private String appealReason;
    private String status;
    private String finalOutcome;
    private String publicOutcomeSummary;
    private String followUpStatus;
    private LocalDateTime submittedAt;
    private LocalDateTime decidedAt;
}

