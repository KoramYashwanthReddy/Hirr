package com.hyrrapp.search.slo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Definition of a Service Level Objective (SLO) target for HUSP (Module 55).
 * Explicitly distinguishes proposed targets from approved production targets.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchSloTarget {

    private SearchSliType sliType;
    private double targetValue;
    private String unit;
    private String comparisonOperator; // ">=" or "<="
    private String measurementWindow;   // e.g., "30d rolling window"
    private String approvalStatus;      // "PROPOSED" vs "APPROVED"
    private String description;
    private String telemetrySource;

    public boolean isCompliant(double measuredValue) {
        if (">=".equals(comparisonOperator)) {
            return measuredValue >= targetValue;
        } else if ("<=".equals(comparisonOperator)) {
            return measuredValue <= targetValue;
        }
        return false;
    }
}

