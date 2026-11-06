package com.hyrrapp.modules.resumeintelligence.skills.model;

import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillMatchMethod;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillMatchStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministically resolved canonical skill matched from resume content.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CanonicalSkillMatch {

    private Long canonicalSkillId;
    private String canonicalName;
    private String originalTerm;
    private String category;
    private SkillMatchMethod matchMethod;
    private SkillMatchStatus matchStatus;
    private Double confidenceScore;
    private String sourceSection;
    private Integer sourceLine;
    private boolean requiresConfirmation;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

