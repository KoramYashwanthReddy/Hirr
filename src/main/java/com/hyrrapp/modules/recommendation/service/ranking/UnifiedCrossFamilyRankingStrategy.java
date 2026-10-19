package com.hyrrapp.modules.recommendation.service.ranking;

import com.hyrrapp.modules.recommendation.dto.ranking.RankableItem;
import com.hyrrapp.modules.recommendation.dto.ranking.RankedResult;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.enums.RankingFamily;
import com.hyrrapp.modules.recommendation.enums.RankingStrategyType;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Strategy implementation for composite, multi-family feeds.
 * Solves the critical architectural requirement: calibrated cross-type ordering WITHOUT
 * falsely conflating raw compatibility, similarity, and action urgency scores.
 */
@Component
public class UnifiedCrossFamilyRankingStrategy implements RecommendationRankingStrategy {

    private static final Map<RankingFamily, Double> FAMILY_PRIORITY_WEIGHTS = Map.of(
            RankingFamily.WORKFLOW_PRODUCTIVITY, 1.20,
            RankingFamily.TALENT_ACQUISITION, 1.00,
            RankingFamily.OPPORTUNITY_MATCHING, 1.00,
            RankingFamily.CAREER_DEVELOPMENT, 0.90,
            RankingFamily.PROFESSIONAL_GRAPH, 0.85
    );

    @Override
    public boolean supports(RankingFamily family, ScoreSemantics semantics) {
        return true; // Universal fallback
    }

    @Override
    public RankingStrategyType getStrategyType() {
        return RankingStrategyType.UNIFIED_CROSS_FAMILY_STRATEGY;
    }

    @Override
    public <T> List<RankedResult<T>> rank(List<RankableItem<T>> items, RankingContext context) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }

        List<RankedResult<T>> evaluated = new ArrayList<>();

        for (RankableItem<T> item : items) {
            double raw = item.getRawScore() != null ? item.getRawScore() : 50.0;
            double normalized = Math.min(100.0, Math.max(0.0, raw));
            RankingFamily family = item.resolveRankingFamily();
            double familyWeight = FAMILY_PRIORITY_WEIGHTS.getOrDefault(family, 1.0);

            Map<String, Double> breakdown = new LinkedHashMap<>();
            breakdown.put("base_score", normalized);
            breakdown.put("family_calibration_weight", familyWeight);

            double finalScore = Math.min(100.0, Math.max(0.0, normalized * familyWeight));
            finalScore = Math.round(finalScore * 10.0) / 10.0;
            breakdown.put("calibrated_cross_family_score", finalScore);

            String explanation = (item.getInitialExplanation() != null && !item.getInitialExplanation().isBlank())
                    ? item.getInitialExplanation() + " [" + family.getDisplayName() + "]"
                    : "Ranked via calibrated " + family.getDisplayName() + " policy";

            RankedResult<T> result = RankedResult.<T>builder()
                    .id(item.getId())
                    .targetId(item.getTargetId())
                    .category(item.getCategory())
                    .rankingFamily(family)
                    .scoreSemantics(item.getScoreSemantics() != null ? item.getScoreSemantics() : ScoreSemantics.JOB_RELEVANCE_SCORE)
                    .rawScore(raw)
                    .normalizedScore(normalized)
                    .finalRankScore(finalScore)
                    .priority(item.getPriority())
                    .rankingExplanation(explanation)
                    .scoreBreakdown(breakdown)
                    .matchHighlights(item.getMatchHighlights())
                    .payload(item.getPayload())
                    .build();

            evaluated.add(result);
        }

        // Deterministic Tie-breaking: FinalScore desc -> Family ordinal -> ID asc
        evaluated.sort((a, b) -> {
            int cmp = Double.compare(b.getFinalRankScore(), a.getFinalRankScore());
            if (cmp != 0) return cmp;

            int famCmp = Integer.compare(a.getRankingFamily().ordinal(), b.getRankingFamily().ordinal());
            if (famCmp != 0) return famCmp;

            return a.getId().compareTo(b.getId());
        });

        // Assign 1-based ranks
        for (int i = 0; i < evaluated.size(); i++) {
            evaluated.get(i).setRank(i + 1);
        }

        return evaluated;
    }
}
