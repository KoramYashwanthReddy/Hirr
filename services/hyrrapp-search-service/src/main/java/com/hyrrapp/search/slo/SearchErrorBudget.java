package com.hyrrapp.search.slo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Error budget calculation and consumption tracking for HUSP SLOs (Module 55).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchErrorBudget {

    private SearchSliType sliType;
    private double totalBudgetPercent;
    private double consumedBudgetPercent;
    private double remainingBudgetPercent;
    private double burnRate1h;
    private double burnRate24h;
    private String budgetStatus; // "HEALTHY", "ELEVATED_BURN", "EXHAUSTED"

    public static SearchErrorBudget calculate(SearchSliType sliType, double sloTargetPercent, double measuredValuePercent, double currentBurnRate) {
        double totalBudget = Math.max(0.0, 100.0 - sloTargetPercent);
        double actualErrorPercent = Math.max(0.0, 100.0 - measuredValuePercent);
        double consumedBudget = totalBudget > 0.0 ? (actualErrorPercent / totalBudget) * 100.0 : 0.0;
        double remainingBudget = Math.max(0.0, 100.0 - consumedBudget);

        String status = "HEALTHY";
        if (remainingBudget <= 0.0) {
            status = "EXHAUSTED";
        } else if (currentBurnRate > 2.0 || remainingBudget < 30.0) {
            status = "ELEVATED_BURN";
        }

        return SearchErrorBudget.builder()
                .sliType(sliType)
                .totalBudgetPercent(totalBudget)
                .consumedBudgetPercent(Math.min(100.0, consumedBudget))
                .remainingBudgetPercent(remainingBudget)
                .burnRate1h(currentBurnRate)
                .burnRate24h(currentBurnRate)
                .budgetStatus(status)
                .build();
    }
}

