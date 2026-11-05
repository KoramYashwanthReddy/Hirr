package com.hyrrapp.search.ranking.benchmark;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Standard graded relevance scale for HUSP search evaluation (Module 31).
 */
@Getter
@RequiredArgsConstructor
public enum RelevanceGrade {

    IRRELEVANT(0, "Irrelevant — no topical, contextual, or entity match"),
    PARTIALLY_RELEVANT(1, "Partially relevant — partial skill, domain, role, or secondary keyword match"),
    HIGHLY_RELEVANT(2, "Highly relevant — exact skill, title, entity name, or primary intent match");

    private final int value;
    private final String description;

    public boolean isRelevantAtLeast(RelevanceGrade threshold) {
        if (threshold == null) {
            return this.value > 0;
        }
        return this.value >= threshold.getValue();
    }
}

