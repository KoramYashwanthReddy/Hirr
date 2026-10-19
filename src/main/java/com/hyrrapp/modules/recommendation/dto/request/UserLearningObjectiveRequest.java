package com.hyrrapp.modules.recommendation.dto.request;

import com.hyrrapp.modules.recommendation.enums.LearningObjectiveStatus;
import com.hyrrapp.modules.recommendation.enums.SkillPriority;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Payload for creating or updating a user's learning objective.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserLearningObjectiveRequest {

    private Long skillId;

    @NotBlank(message = "Skill name cannot be blank")
    private String skillName;

    private String targetRole;

    private LearningObjectiveStatus status;

    private SkillPriority priority;

    private String notes;

    private LocalDateTime targetCompletionDate;
}
