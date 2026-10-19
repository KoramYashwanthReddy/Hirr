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
 * Strategy implementation for Talent Acquisition (Candidate Discovery, Similar Candidates, Talent Pools).
 * Ranks candidates using 7-dimension compatibility, seniority fit, verified skills, and application state.
 */
@Component
public class TalentAcquisitionRankingStrategy implements RecommendationRankingStrategy {

    @Override
    public boolean supports(RankingFamily family, ScoreSemantics semantics) {
        if (family == RankingFamily.TALENT_ACQUISITION) {
            return true;
        }
        return semantics == ScoreSemantics.CANDIDATE_COMPATIBILITY_SCORE ||
                semantics == ScoreSemantics.CANDIDATE_SIMILARITY_SCORE ||
                semantics == ScoreSemantics.TALENT_POOL_RELEVANCE;
    }

    @Override
    public RankingStrategyType getStrategyType() {
        return RankingStrategyType.TALENT_ACQUISITION_STRATEGY;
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
            breakdown.put("base_compatibility", normalized);

            // 1. Applied candidate signal
            double appBonus = 0.0;
            if (Boolean.TRUE.equals(item.getContextualSignals().get("hasApplied"))) {
                appBonus = 5.0;
                breakdown.put("applied_candidate_bonus", 5.0);
            }

            // 2. Verified skills bonus
            double verifiedBonus = 0.0;
            Object verifiedCount = item.getContextualSignals().get("verifiedSkillsCount");
            if (verifiedCount instanceof Number num && num.intValue() >= 3) {
                verifiedBonus = 3.0;
                breakdown.put("verified_skills_bonus", 3.0);
            }

            // 3. Active job seeker signal
            double activeBonus = 0.0;
            Object avail = item.getContextualSignals().get("availabilityStatus");
            if (avail != null && "ACTIVELY_LOOKING".equalsIgnoreCase(avail.toString())) {
                activeBonus = 3.0;
                breakdown.put("actively_looking_bonus", 3.0);
            }

            double finalScore = Math.min(100.0, Math.max(0.0, normalized + appBonus + verifiedBonus + activeBonus));
            finalScore = Math.round(finalScore * 10.0) / 10.0;
            breakdown.put("final_calibrated_score", finalScore);

            String explanation = buildExplanation(item, normalized, appBonus, activeBonus);

            RankedResult<T> result = RankedResult.<T>builder()
                    .id(item.getId())
                    .targetId(item.getTargetId())
                    .category(item.getCategory())
                    .rankingFamily(RankingFamily.TALENT_ACQUISITION)
                    .scoreSemantics(item.getScoreSemantics() != null ? item.getScoreSemantics() : ScoreSemantics.CANDIDATE_COMPATIBILITY_SCORE)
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

        // Deterministic Tie-breaking: FinalScore desc -> Experience desc -> Candidate ID desc
        evaluated.sort((a, b) -> {
            int cmp = Double.compare(b.getFinalRankScore(), a.getFinalRankScore());
            if (cmp != 0) return cmp;

            Double expA = extractExperience(a);
            Double expB = extractExperience(b);
            int expCmp = Double.compare(expB, expA);
            if (expCmp != 0) return expCmp;

            return a.getId().compareTo(b.getId());
        });

        // Assign 1-based ranks
        for (int i = 0; i < evaluated.size(); i++) {
            evaluated.get(i).setRank(i + 1);
        }

        return evaluated;
    }

    private <T> Double extractExperience(RankedResult<T> res) {
        if (res.getScoreBreakdown() != null && res.getScoreBreakdown().containsKey("yearsOfExperience")) {
            return res.getScoreBreakdown().get("yearsOfExperience");
        }
        return 0.0;
    }

    private <T> String buildExplanation(RankableItem<T> item, double normalized, double appBonus, double activeBonus) {
        StringBuilder sb = new StringBuilder();
        sb.append("Compatibility: ").append((int) normalized).append("%");
        if (item.getMatchHighlights() != null && !item.getMatchHighlights().isEmpty()) {
            sb.append(" (").append(String.join(", ", item.getMatchHighlights())).append(")");
        }
        if (appBonus > 0) {
            sb.append(" • Active Applicant");
        }
        if (activeBonus > 0) {
            sb.append(" • Actively Looking");
        }
        return sb.toString();
    }
}
