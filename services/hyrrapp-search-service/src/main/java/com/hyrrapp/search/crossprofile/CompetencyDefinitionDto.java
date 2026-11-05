package com.hyrrapp.search.crossprofile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Structural definition of a functional competency and its contributing canonical skills (Module 69).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompetencyDefinitionDto {

    private String competencyId;
    private String name;
    private String category;
    private String description;

    @Builder.Default
    private List<String> mappedCanonicalSkills = new ArrayList<>();

    @Builder.Default
    private int minimumSkillsRequired = 1;
}

