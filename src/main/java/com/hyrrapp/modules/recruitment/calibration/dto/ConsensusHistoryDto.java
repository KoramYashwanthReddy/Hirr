package com.hyrrapp.modules.recruitment.calibration.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsensusHistoryDto {

    private Long id;
    private Long workspaceId;
    private Long actorUserId;
    private String actorName;
    private String previousStatus;
    private String newStatus;
    private String consensusOutcome;
    private String rationale;
    private List<String> participatingReviewers;
    private List<String> outstandingReviewers;
    private LocalDateTime createdAt;
}
