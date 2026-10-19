package com.hyrrapp.modules.recommendation.analytics.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Standard relevance grading scale for NDCG@K and ranking evaluation.
 * Higher grades represent stronger verified utility or downstream commitment.
 */
@Getter
@RequiredArgsConstructor
public enum RelevanceGrade {
    GRADE_3_HIGHLY_RELEVANT(3.0, "Downstream conversion: Applied, Hired, or Candidate Shortlisted"),
    GRADE_2_RELEVANT(2.0, "Positive engagement: Job Saved, Explicit Helpful Feedback, or High Match Score (>=85%)"),
    GRADE_1_MARGINALLY_RELEVANT(1.0, "Exploratory engagement: Clicked or Dwell Time > 5 seconds"),
    GRADE_0_NOT_RELEVANT(0.0, "Unengaged or negative feedback: Dismissed, Not Interested, or Ignored");

    private final double value;
    private final String description;
}
