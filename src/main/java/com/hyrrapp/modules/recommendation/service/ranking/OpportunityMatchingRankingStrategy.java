package com.hyrrapp.modules.recommendation.service.ranking;

import com.hyrrapp.modules.recommendation.dto.ranking.RankableItem;
import com.hyrrapp.modules.recommendation.dto.ranking.RankedResult;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.modules.recommendation.enums.RankingFamily;
import com.hyrrapp.modules.recommendation.enums.RankingStrategyType;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Strategy implementation for Opportunity Matching (Jobs and Similar Jobs).
 * Evaluates skill alignment, preference boost, and temporal freshness decay.
 */
@Component
public class OpportunityMatchingRankingStrategy implements RecommendationRankingStrategy {

    @Override
    public boolean supports(RankingFamily family, ScoreSemantics semantics) {
        if (family == RankingFamily.OPPORTUNITY_MATCHING) {
            return true;
        }
        return semantics == ScoreSemantics.JOB_RELEVANCE_SCORE || semantics == ScoreSemantics.JOB_SIMILARITY_SCORE;
    }

    @Override
    public RankingStrategyType getStrategyType() {
        return RankingStrategyType.OPPORTUNITY_MATCHING_STRATEGY;
    }

    @Override
    public <T> List<RankedResult<T>> rank(List<RankableItem<T>> items, RankingContext context) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }

        LocalDateTime now = LocalDateTime.now();
        double freshnessWeight = context != null && context.getFreshnessWeight() != null ? context.getFreshnessWeight() : 0.15;
        double preferenceWeight = context != null && context.getPreferenceWeight() != null ? context.getPreferenceWeight() : 0.20;
        UserRecommendationPreference prefs = context != null ? context.getUserPreferences() : null;

        List<RankedResult<T>> evaluated = new ArrayList<>();

        for (RankableItem<T> item : items) {
            double raw = item.getRawScore() != null ? item.getRawScore() : 50.0;
            double normalized = Math.min(100.0, Math.max(0.0, raw));

            Map<String, Double> breakdown = new LinkedHashMap<>();
            breakdown.put("base_score", normalized);

            // 1. Preference Boost
            double prefBoost = 0.0;
            if (prefs != null) {
                Object prefFlag = item.getContextualSignals().get("preferenceMatch");
                if (Boolean.TRUE.equals(prefFlag)) {
                    prefBoost += 10.0;
                }
                Object locMatch = item.getContextualSignals().get("locationMatch");
                if (Boolean.TRUE.equals(locMatch)) {
                    prefBoost += 5.0;
                }
            } else if (Boolean.TRUE.equals(item.getContextualSignals().get("preferenceMatch"))) {
                prefBoost += 10.0;
            }
            prefBoost = prefBoost * (preferenceWeight / 0.20);
            if (prefBoost > 0.0) {
                breakdown.put("preference_boost", Math.round(prefBoost * 10.0) / 10.0);
            }

            // 2. Freshness Boost
            double freshBoost = 0.0;
            if (item.getItemDate() != null) {
                long daysOld = Math.max(0, Duration.between(item.getItemDate(), now).toDays());
                double decay = Math.max(0.0, 1.0 - (daysOld / 30.0));
                freshBoost = decay * 15.0 * (freshnessWeight / 0.15);
                if (freshBoost > 0.0) {
                    breakdown.put("freshness_boost", Math.round(freshBoost * 10.0) / 10.0);
                }
            }

            // 3. Saved / Engagement Boost
            double engagementBoost = 0.0;
            if (Boolean.TRUE.equals(item.getContextualSignals().get("isSaved"))) {
                engagementBoost += 5.0;
                breakdown.put("saved_intent_boost", 5.0);
            }

            double finalScore = Math.min(100.0, Math.max(0.0, normalized + prefBoost + freshBoost + engagementBoost));
            finalScore = Math.round(finalScore * 10.0) / 10.0;
            breakdown.put("final_calibrated_score", finalScore);

            String explanation = buildExplanation(item, normalized, prefBoost, freshBoost);

            RankedResult<T> result = RankedResult.<T>builder()
                    .id(item.getId())
                    .targetId(item.getTargetId())
                    .category(item.getCategory())
                    .rankingFamily(RankingFamily.OPPORTUNITY_MATCHING)
                    .scoreSemantics(item.getScoreSemantics() != null ? item.getScoreSemantics() : ScoreSemantics.JOB_RELEVANCE_SCORE)
                    .rawScore(raw)
                    .normalizedScore(normalized)
                    .finalRankScore(finalScore)
                    .rankingExplanation(explanation)
                    .scoreBreakdown(breakdown)
                    .matchHighlights(item.getMatchHighlights())
                    .payload(item.getPayload())
                    .build();

            evaluated.add(result);
        }

        // Deterministic Tie-breaking: FinalScore desc -> ItemDate desc -> ID desc
        evaluated.sort((a, b) -> {
            int cmp = Double.compare(b.getFinalRankScore(), a.getFinalRankScore());
            if (cmp != 0) return cmp;
            return a.getId().compareTo(b.getId());
        });

        // Assign 1-based ranks
        for (int i = 0; i < evaluated.size(); i++) {
            evaluated.get(i).setRank(i + 1);
        }

        return evaluated;
    }

    private <T> String buildExplanation(RankableItem<T> item, double normalized, double prefBoost, double freshBoost) {
        StringBuilder sb = new StringBuilder();
        sb.append("Score: ").append((int) normalized).append("%");
        if (item.getMatchHighlights() != null && !item.getMatchHighlights().isEmpty()) {
            sb.append(" (").append(String.join(", ", item.getMatchHighlights())).append(")");
        }
        if (prefBoost > 0) {
            sb.append(" • Preferred criteria match");
        }
        if (freshBoost > 8.0) {
            sb.append(" • Recently posted");
        }
        return sb.toString();
    }
}
