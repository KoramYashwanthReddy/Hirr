package com.hyrrapp.modules.resumeintelligence.skills.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A skill-like term found in an explicit skills or project section that does not map to any taxonomy skill.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnrecognizedSkillTerm {

    private String originalTerm;
    private String normalizedTerm;
    private String sourceSection;
    private Integer sourceLine;
    private int occurrences;
    private String notes;
}

