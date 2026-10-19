package com.hyrrapp.modules.recommendation.service.ranking;

import com.hyrrapp.modules.recommendation.dto.ranking.RankableItem;
import com.hyrrapp.modules.recommendation.dto.ranking.RankedResult;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.RankingFamily;
import com.hyrrapp.modules.recommendation.enums.RankingStrategyType;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Strategy implementation for Workflow Productivity (Recruiter Next Actions, Interview Preparation).
 * Ranks tasks and interview events using explicit SLA deadlines, blocker severity, and business priority.
 */
@Component
public class WorkflowProductivityRankingStrategy implements RecommendationRankingStrategy {

    @Override
    public boolean supports(RankingFamily family, ScoreSemantics semantics) {
        if (family == RankingFamily.WORKFLOW_PRODUCTIVITY) {
            return true;
        }
        return semantics == ScoreSemantics.ACTION_PRIORITY ||
                semantics == ScoreSemantics.INTERVIEW_PREPARATION_PRIORITY;
    }

    @Override
    public RankingStrategyType getStrategyType() {
        return RankingStrategyType.WORKFLOW_PRODUCTIVITY_STRATEGY;
    }

    @Override
    public <T> List<RankedResult<T>> rank(List<RankableItem<T>> items, RankingContext context) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }

        List<RankedResult<T>> evaluated = new ArrayList<>();

        for (RankableItem<T> item : items) {
            HiringActionPriority prio = item.getPriority() != null ? item.getPriority() : HiringActionPriority.MEDIUM;
            double baseScore = priorityToBaseScore(prio);

            Map<String, Double> breakdown = new LinkedHashMap<>();
            breakdown.put("priority_base_score", baseScore);
            breakdown.put("priority_weight", (double) getPriorityWeight(prio));

            // 1. Overdue SLA escalation
            double overdueBoost = 0.0;
            Object overdueHrs = item.getContextualSignals().get("overdueHours");
            if (overdueHrs instanceof Number num && num.doubleValue() > 0) {
                overdueBoost = Math.min(15.0, num.doubleValue() > 24 ? 15.0 : 10.0);
                breakdown.put("sla_overdue_boost", overdueBoost);
            }

            // 2. Workflow blocker signal
            double blockerBoost = 0.0;
            if (Boolean.TRUE.equals(item.getContextualSignals().get("isBlocker"))) {
                blockerBoost = 10.0;
                breakdown.put("workflow_blocker_boost", 10.0);
            }

            double finalScore = Math.min(100.0, Math.max(0.0, baseScore + overdueBoost + blockerBoost));
            breakdown.put("final_calibrated_score", finalScore);

            String explanation = buildExplanation(item, prio, overdueBoost, blockerBoost);

            RankedResult<T> result = RankedResult.<T>builder()
                    .id(item.getId())
                    .targetId(item.getTargetId())
                    .category(item.getCategory())
                    .rankingFamily(RankingFamily.WORKFLOW_PRODUCTIVITY)
                    .scoreSemantics(item.getScoreSemantics() != null ? item.getScoreSemantics() : ScoreSemantics.ACTION_PRIORITY)
                    .rawScore(item.getRawScore() != null ? item.getRawScore() : baseScore)
                    .normalizedScore(baseScore)
                    .finalRankScore(finalScore)
                    .priority(prio)
                    .rankingExplanation(explanation)
                    .scoreBreakdown(breakdown)
                    .matchHighlights(item.getMatchHighlights())
                    .payload(item.getPayload())
                    .build();

            evaluated.add(result);
        }

        // Deterministic Tie-breaking: Priority Weight desc -> FinalScore desc -> Deadline asc -> ID asc
        evaluated.sort((a, b) -> {
            int pA = getPriorityWeight(a.getPriority());
            int pB = getPriorityWeight(b.getPriority());
            int pCmp = Integer.compare(pB, pA);
            if (pCmp != 0) return pCmp;

            int scoreCmp = Double.compare(b.getFinalRankScore(), a.getFinalRankScore());
            if (scoreCmp != 0) return scoreCmp;

            LocalDateTime dlA = extractDeadline(a, items);
            LocalDateTime dlB = extractDeadline(b, items);
            int dlCmp = dlA.compareTo(dlB);
            if (dlCmp != 0) return dlCmp;

            return a.getId().compareTo(b.getId());
        });

        // Assign 1-based ranks
        for (int i = 0; i < evaluated.size(); i++) {
            evaluated.get(i).setRank(i + 1);
        }

        return evaluated;
    }

    private int getPriorityWeight(HiringActionPriority priority) {
        if (priority == null) return 2;
        return switch (priority) {
            case CRITICAL -> 4;
            case HIGH -> 3;
            case MEDIUM -> 2;
            case LOW -> 1;
        };
    }

    private double priorityToBaseScore(HiringActionPriority priority) {
        if (priority == null) return 50.0;
        return switch (priority) {
            case CRITICAL -> 100.0;
            case HIGH -> 75.0;
            case MEDIUM -> 50.0;
            case LOW -> 25.0;
        };
    }

    private <T> LocalDateTime extractDeadline(RankedResult<T> res, List<RankableItem<T>> items) {
        for (RankableItem<T> item : items) {
            if (item.getId().equals(res.getId()) && item.getDeadline() != null) {
                return item.getDeadline();
            }
        }
        return LocalDateTime.MAX;
    }

    private <T> String buildExplanation(RankableItem<T> item, HiringActionPriority prio, double overdueBoost, double blockerBoost) {
        StringBuilder sb = new StringBuilder();
        sb.append(prio.name()).append(" Priority: ");
        if (item.getInitialExplanation() != null && !item.getInitialExplanation().isBlank()) {
            sb.append(item.getInitialExplanation());
        } else {
            sb.append("Action required to advance workflow");
        }
        if (overdueBoost > 0) {
            sb.append(" • SLA Overdue");
        }
        if (blockerBoost > 0) {
            sb.append(" • Blocks subsequent stage");
        }
        return sb.toString();
    }
}
