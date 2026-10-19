package com.hyrrapp.modules.recommendation.dto.ranking;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.RankingFamily;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Universal candidate item presented to the unified ranking engine.
 * Encapsulates the recommendation identifier, category, raw score, explicit semantics,
 * temporal metadata, contextual signals, and underlying payload.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RankableItem<T> {

    /**
     * Unique stable recommendation identifier (e.g. "job:101", "cand:202", "act:app:303").
     */
    private String id;

    /**
     * Database target entity ID (e.g. Job ID, Candidate ID, Task ID).
     */
    private Long targetId;

    /**
     * Categorical classification.
     */
    private RecommendationCategory category;

    /**
     * Ranking family (derived automatically if null).
     */
    private RankingFamily rankingFamily;

    /**
     * Explicit semantics of the raw score.
     */
    private ScoreSemantics scoreSemantics;

    /**
     * Raw score as emitted by the source engine.
     */
    private Double rawScore;

    /**
     * Optional business priority (predominantly for workflow & interview preparation items).
     */
    private HiringActionPriority priority;

    /**
     * Creation or publish timestamp (used for freshness decay modeling).
     */
    private LocalDateTime itemDate;

    /**
     * Operational deadline timestamp (used for SLA urgency calculations).
     */
    private LocalDateTime deadline;

    /**
     * Human-readable concise explanation of initial qualification.
     */
    private String initialExplanation;

    /**
     * Key matching attribute tags or highlights.
     */
    @Builder.Default
    private List<String> matchHighlights = new ArrayList<>();

    /**
     * Arbitrary contextual signals used by ranking strategies
     * (e.g. "matchedSkillsCount", "locationMatch", "preferenceMatch", "isSaved", "hasApplied", "overdueHours").
     */
    @Builder.Default
    private Map<String, Object> contextualSignals = new HashMap<>();

    /**
     * Underlying domain DTO or entity payload preserved through ranking.
     */
    private T payload;

    public RankingFamily resolveRankingFamily() {
        if (this.rankingFamily != null) {
            return this.rankingFamily;
        }
        return RankingFamily.fromCategory(this.category);
    }
}
