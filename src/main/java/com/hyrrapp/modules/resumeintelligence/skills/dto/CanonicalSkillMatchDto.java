package com.hyrrapp.modules.resumeintelligence.skills.dto;

import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillMatchMethod;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillMatchStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CanonicalSkillMatchDto {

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
    private List<String> warnings;
}

