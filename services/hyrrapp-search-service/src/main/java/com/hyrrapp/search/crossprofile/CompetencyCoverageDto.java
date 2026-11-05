package com.hyrrapp.search.crossprofile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Functional competency coverage evaluation for a candidate comparison cohort (Module 69).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompetencyCoverageDto {

    private String competencyId;
    private String competencyName;
    private String category;
    private boolean satisfied;

    @Builder.Default
    private List<Long> candidatesCovering = new ArrayList<>();

    @Builder.Default
    private List<String> contributingSkills = new ArrayList<>();

    @Builder.Default
    private List<String> missingSkills = new ArrayList<>();
}

