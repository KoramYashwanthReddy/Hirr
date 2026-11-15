package com.hyrrapp.modules.application.transparency.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplicationNextStepDto {

    private String id;
    private String title;
    private String description;

    /**
     * CANDIDATE or EMPLOYER
     */
    private String ownerType;

    /**
     * MANDATORY, OPTIONAL, or INFORMATIONAL
     */
    private String obligationType;

    /**
     * PENDING, WAITING_ON_EMPLOYER, COMPLETED, EXPIRED, CLOSED, or NOT_APPLICABLE
     */
    private String status;

    private String actionUrl;
    private String actionLabel;
    private String deadlineId;
    private LocalDateTime dueAt;
    private LocalDateTime completedAt;
    private boolean isCandidateActionRequired;
    private boolean isCompleted;
}

