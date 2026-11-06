package com.hyrrapp.modules.resumeintelligence.comparison.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComparisonSummaryDto {

    private int totalChanges;
    private int addedCount;
    private int removedCount;
    private int modifiedCount;
    private int unchangedCount;
    private int extractionDifferenceCount;

    private int skillChangesCount;
    private int employmentChangesCount;
    private int educationChangesCount;
    private int qualificationChangesCount;

    private Integer qualityScoreDelta;
    private boolean isContentIdentical;
    private String summaryHeadline;

    @Builder.Default
    private List<String> changeHighlights = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

