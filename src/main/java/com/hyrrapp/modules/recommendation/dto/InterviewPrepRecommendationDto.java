package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.HiringActionStatus;
import com.hyrrapp.modules.recommendation.enums.InterviewPrepCategory;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Interview preparation guidance and question recommendation DTO for evaluators & hiring managers.
 * Module 20: Hiring Manager, Interview & Interview Preparation Recommendation Engine.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterviewPrepRecommendationDto extends BaseRecommendationDto {

    private String recommendationId;
    private InterviewPrepCategory prepCategory;
    private HiringActionPriority priority;
    private HiringActionStatus status;
    private Double score;
    @Builder.Default
    private String scoreType = "INTERVIEW_PREPARATION_PRIORITY";
    private String title;

    private Long interviewId;
    private Long applicationId;
    private Long candidateId;
    private Long jobId;

    private String candidateName;
    private String candidateHeadline;
    private String jobTitle;
    private String roundType; // TECHNICAL, SYSTEM_DESIGN, HR, MANAGERIAL
    private LocalDateTime scheduledAt;
    private Integer durationMinutes;
    private String locationOrLink;

    private LocalDateTime deadline;
    private Long hoursUntilInterview;
    private Long hoursOverdue;

    private String actionUrl;
    private String actionButtonText;

    private boolean prepChecklistCompleted;
    private boolean reviewedCandidateProfile;
    private boolean reviewedJobRequirements;
    private boolean reviewedQuestions;
    private boolean reviewedRubric;

    @Builder.Default
    private List<String> skillsToProbe = new ArrayList<>();

    private String suggestedRubric;

    @Builder.Default
    private List<String> sampleQuestions = new ArrayList<>();

    private String evaluationGuidance;

    @Builder.Default
    private Map<String, Object> supportingEvidence = new HashMap<>();

    public int getPriorityWeight() {
        if (priority == null) return 1;
        return switch (priority) {
            case CRITICAL -> 4;
            case HIGH -> 3;
            case MEDIUM -> 2;
            case LOW -> 1;
        };
    }
}
