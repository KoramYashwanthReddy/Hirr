package com.hyrrapp.search.crossprofile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Summary of a candidate profile's skills and satisfied competencies in a comparison cohort (Module 69).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileSkillSummaryDto {

    private Long candidateId;
    private String candidateName;
    private String headline;
    private Double experienceYears;
    private String currentCompany;

    @Builder.Default
    private List<String> rawSkills = new ArrayList<>();

    @Builder.Default
    private List<String> canonicalSkills = new ArrayList<>();

    @Builder.Default
    private List<String> uniqueSkills = new ArrayList<>();

    @Builder.Default
    private List<String> satisfiedCompetencies = new ArrayList<>();
}

