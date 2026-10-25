package com.hyrrapp.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.recommendation.enums.LearningObjectiveStatus;
import com.hyrrapp.recommendation.enums.SkillPriority;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserLearningObjectiveDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long userId;
    private Long skillId;
    private String skillName;
    private String targetRole;
    private LearningObjectiveStatus status;
    private SkillPriority priority;
    private String notes;
    private LocalDateTime targetCompletionDate;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
