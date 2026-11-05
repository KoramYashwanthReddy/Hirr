package com.hyrrapp.search.handover;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Summary record capturing the canonical status and evidence for an individual HUSP module (1–60).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModuleCompletionSummary {
    private int moduleNumber;
    private String title;
    private String category;
    private String status;
    private String primaryEvidence;
    private String testStatus;
    private String remainingGaps;
}

