package com.hyrrapp.modules.recommendation.dto;

import com.hyrrapp.modules.recommendation.enums.CandidateActionPriority;
import com.hyrrapp.modules.recommendation.enums.CandidateActionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Deterministic next-best action recommendation for a candidate (Module 31).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateNextActionDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String actionId;
    private CandidateActionType actionType;
    private String title;
    private String description;
    private CandidateActionPriority priority;
    private String actionUrl;
    private Long entityId;
    private String entityType; // e.g. "APPLICATION", "INTERVIEW", "JOB_OFFER", "USER_PROFILE"
    private LocalDateTime deadline;
    private String reason;
    private Instant generatedAt;
}

