package com.hyrrapp.modules.recommendation.dto;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Common baseline contract shared across all HirrApp recommendation response entities.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public abstract class BaseRecommendationDto {

    /**
     * Unique stable identifier for this recommendation instance (UUID string).
     */
    private String id;

    /**
     * Categorical classification of the recommendation.
     */
    private RecommendationCategory category;

    /**
     * Database identifier of the recommended entity (Job ID, User ID, Company ID, etc.).
     */
    private Long targetId;

    /**
     * Normalized match/relevance score bounded between 0 and 100.
     */
    private Integer matchScore;

    /**
     * Human-readable concise summary of why this recommendation was generated.
     */
    private String explanation;

    /**
     * Key matching attributes or tags (e.g. shared skills, location match).
     */
    @Builder.Default
    private List<String> matchHighlights = new ArrayList<>();

    /**
     * Timestamp when the recommendation was evaluated and assembled.
     */
    private LocalDateTime recommendedAt;

    /**
     * Optional analytics correlation tracking identifier.
     */
    private String trackingId;
}
