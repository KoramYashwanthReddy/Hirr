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
 * Strategy implementation for Career Development (Skills Gap, Career Growth).
 * Ranks skill learning opportunities by market frequency, requisition demand, and target role impact.
 */
@Component
public class CareerDevelopmentRankingStrategy implements RecommendationRankingStrategy {

    @Override
    public boolean supports(RankingFamily family, ScoreSemantics semantics) {
        if (family == RankingFamily.CAREER_DEVELOPMENT) {
            return true;
        }
        return semantics == ScoreSemantics.SKILL_GROWTH_SCORE;
    }

    @Override
    public RankingStrategyType getStrategyType() {
        return RankingStrategyType.CAREER_DEVELOPMENT_STRATEGY;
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

            Map<String, Double> breakdown = new LinkedHashMap<>();
            breakdown.put("base_skill_impact", normalized);

            // 1. Target role alignment
            double targetRoleBoost = 0.0;
            if (Boolean.TRUE.equals(item.getContextualSignals().get("isTargetCareerTrack"))) {
                targetRoleBoost = 10.0;
                breakdown.put("target_role_alignment_boost", 10.0);
            }

            // 2. High market demand
            double demandBoost = 0.0;
            Object demand = item.getContextualSignals().get("marketDemand");
            if (demand != null && ("HIGH".equalsIgnoreCase(demand.toString()) || "CRITICAL".equalsIgnoreCase(demand.toString()))) {
                demandBoost = 5.0;
                breakdown.put("high_market_demand_boost", 5.0);
            }

            double finalScore = Math.min(100.0, Math.max(0.0, normalized + targetRoleBoost + demandBoost));
            finalScore = Math.round(finalScore * 10.0) / 10.0;
            breakdown.put("final_calibrated_score", finalScore);

            String explanation = buildExplanation(item, normalized, targetRoleBoost, demandBoost);

            RankedResult<T> result = RankedResult.<T>builder()
                    .id(item.getId())
                    .targetId(item.getTargetId())
                    .category(item.getCategory())
                    .rankingFamily(RankingFamily.CAREER_DEVELOPMENT)
                    .scoreSemantics(item.getScoreSemantics() != null ? item.getScoreSemantics() : ScoreSemantics.SKILL_GROWTH_SCORE)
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

        // Deterministic Tie-breaking: FinalScore desc -> ID asc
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

    private <T> String buildExplanation(RankableItem<T> item, double normalized, double targetRoleBoost, double demandBoost) {
        StringBuilder sb = new StringBuilder();
        sb.append("Impact Score: ").append((int) normalized).append(" pts");
        if (item.getMatchHighlights() != null && !item.getMatchHighlights().isEmpty()) {
            sb.append(" (").append(String.join(", ", item.getMatchHighlights())).append(")");
        }
        if (targetRoleBoost > 0) {
            sb.append(" • High impact on target role");
        }
        if (demandBoost > 0) {
            sb.append(" • In-demand skill in active requisitions");
        }
        return sb.toString();
    }
}
