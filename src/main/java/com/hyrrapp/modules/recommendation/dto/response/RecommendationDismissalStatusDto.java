package com.hyrrapp.modules.recommendation.dto.response;

import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Detailed status representation of whether a recommendation target is currently suppressed or active.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationDismissalStatusDto {

    private RecommendationCategory category;
    private Long targetId;
    private boolean suppressed;
    private boolean active;
    private FeedbackType feedbackType;
    private String reason;
    private LocalDateTime dismissedAt;
    private LocalDateTime expiresAt;
    private boolean expired;
}
