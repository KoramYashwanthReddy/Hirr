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
 * Strategy implementation for Professional Graph (Companies and People/Connections).
 * Ranks entities using mutual connections, shared industry/domain, and organizational affinity.
 */
@Component
public class ProfessionalGraphRankingStrategy implements RecommendationRankingStrategy {

    @Override
    public boolean supports(RankingFamily family, ScoreSemantics semantics) {
        if (family == RankingFamily.PROFESSIONAL_GRAPH) {
            return true;
        }
        return semantics == ScoreSemantics.COMPANY_AFFINITY_SCORE ||
                semantics == ScoreSemantics.CONNECTION_RELEVANCE_SCORE;
    }

    @Override
    public RankingStrategyType getStrategyType() {
        return RankingStrategyType.PROFESSIONAL_GRAPH_STRATEGY;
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
            breakdown.put("base_graph_score", normalized);

            // 1. Mutual connection signal
            double mutualBoost = 0.0;
            Object mutualCount = item.getContextualSignals().get("mutualConnectionsCount");
            if (mutualCount instanceof Number num && num.intValue() > 0) {
                mutualBoost = Math.min(10.0, num.intValue() * 2.0);
                breakdown.put("mutual_connections_boost", mutualBoost);
            }

            // 2. Shared industry signal
            double industryBoost = 0.0;
            if (Boolean.TRUE.equals(item.getContextualSignals().get("sharedIndustry"))) {
                industryBoost = 5.0;
                breakdown.put("shared_industry_boost", 5.0);
            }

            // 3. Actively hiring signal
            double hiringBoost = 0.0;
            if (Boolean.TRUE.equals(item.getContextualSignals().get("activelyHiring"))) {
                hiringBoost = 5.0;
                breakdown.put("actively_hiring_boost", 5.0);
            }

            double finalScore = Math.min(100.0, Math.max(0.0, normalized + mutualBoost + industryBoost + hiringBoost));
            finalScore = Math.round(finalScore * 10.0) / 10.0;
            breakdown.put("final_calibrated_score", finalScore);

            String explanation = buildExplanation(item, normalized, mutualBoost, hiringBoost);

            RankedResult<T> result = RankedResult.<T>builder()
                    .id(item.getId())
                    .targetId(item.getTargetId())
                    .category(item.getCategory())
                    .rankingFamily(RankingFamily.PROFESSIONAL_GRAPH)
                    .scoreSemantics(item.getScoreSemantics() != null ? item.getScoreSemantics() : ScoreSemantics.CONNECTION_RELEVANCE_SCORE)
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

    private <T> String buildExplanation(RankableItem<T> item, double normalized, double mutualBoost, double hiringBoost) {
        StringBuilder sb = new StringBuilder();
        sb.append("Affinity: ").append((int) normalized).append("%");
        if (item.getMatchHighlights() != null && !item.getMatchHighlights().isEmpty()) {
            sb.append(" (").append(String.join(", ", item.getMatchHighlights())).append(")");
        }
        if (mutualBoost > 0) {
            sb.append(" • Shared connections");
        }
        if (hiringBoost > 0) {
            sb.append(" • Actively hiring");
        }
        return sb.toString();
    }
}
