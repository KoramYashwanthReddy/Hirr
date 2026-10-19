package com.hyrrapp.modules.recommendation.dto.response;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Read-only representation of a persisted recommendation history entry.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationHistoryDto {

    private Long id;
    private Long userId;
    private RecommendationCategory category;
    private Long targetId;
    private Double matchScore;
    private String algorithmVersion;
    private String trackingId;
    private Long companyId;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
}
