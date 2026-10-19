package com.hyrrapp.modules.recommendation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;

/**
 * Summary metrics of a user's learning objectives and progress.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LearningProgressSummaryDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private int totalObjectives;
    private int plannedCount;
    private int inProgressCount;
    private int completedCount;
    private int dismissedCount;
    private Double completionRate; // 0.0 - 100.0
}
