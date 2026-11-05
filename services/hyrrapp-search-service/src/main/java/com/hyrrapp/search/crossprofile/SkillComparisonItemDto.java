package com.hyrrapp.search.crossprofile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Granular cross-profile comparison item for a specific skill across candidates (Module 69).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillComparisonItemDto {

    private String canonicalSkillName;
    private String category;
    private CrossProfileComparisonStatus status;
    private CompetencyMatchType matchType;

    @Builder.Default
    private List<Long> candidatesPossessing = new ArrayList<>();

    @Builder.Default
    private List<Long> candidatesMissing = new ArrayList<>();

    @Builder.Default
    private Map<Long, String> originalNamesByCandidate = new HashMap<>();

    @Builder.Default
    private List<String> mappedCompetencies = new ArrayList<>();

    private String explanation;
}

