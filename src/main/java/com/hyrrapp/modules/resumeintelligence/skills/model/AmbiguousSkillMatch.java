package com.hyrrapp.modules.resumeintelligence.skills.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * An extracted term that mapped to multiple canonical skills without deterministic disambiguation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AmbiguousSkillMatch {

    private String originalTerm;
    private String normalizedTerm;
    private String sourceSection;
    private Integer sourceLine;
    private String reason;

    @Builder.Default
    private List<CanonicalSkillMatch> candidateMatches = new ArrayList<>();
}

