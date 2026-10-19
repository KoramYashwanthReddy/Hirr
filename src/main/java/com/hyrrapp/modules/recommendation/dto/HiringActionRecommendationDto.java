package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.HiringActionCategory;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.HiringActionStatus;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Actionable pipeline recommendation DTO for recruiters and hiring managers (Module 19).
 * Strictly typed with scoreType = "ACTION_PRIORITY" to distinguish from similarity or job matching.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HiringActionRecommendationDto extends BaseRecommendationDto {

    private String title;
    private HiringActionCategory actionCategory;
    private HiringActionPriority priority;
    @Builder.Default
    private HiringActionStatus status = HiringActionStatus.RECOMMENDED;

    @Builder.Default
    private String scoreType = "ACTION_PRIORITY";

    private String actionType; // For backward compatibility with legacy consumers
    private Long requisitionId;
    private String requisitionTitle;
    private Long candidateId;
    private String candidateName;
    private String candidateEmail;
    private Long applicationId;
    private String applicationStatus;
    private Long interviewId;
    private String interviewRound;
    private LocalDateTime scheduledAt;
    private Long companyId;
    private String companyName;
    private Long assignedRecruiterId;
    private String assignedRecruiterName;
    private Long daysWaiting;
    private String urgency;
    private String summary;
    private String deepLinkUrl;
    private LocalDateTime deadline;

    @Builder.Default
    private Map<String, Object> supportingEvidence = new HashMap<>();
}
