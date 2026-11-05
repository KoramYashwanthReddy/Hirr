package com.hyrrapp.search.skillmatching;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Metadata descriptor for a canonical skill entry in the skill taxonomy registry (Module 66).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillSynonymEntryDto {

    private String canonicalName;
    private String category;

    @Builder.Default
    private List<String> synonyms = new ArrayList<>();

    @Builder.Default
    private List<String> negativeMatches = new ArrayList<>();
}
