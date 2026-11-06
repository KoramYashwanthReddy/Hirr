package com.hyrrapp.modules.resumeintelligence.skills.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AmbiguousSkillMatchDto {

    private String originalTerm;
    private String normalizedTerm;
    private String sourceSection;
    private Integer sourceLine;
    private String reason;
    private List<CanonicalSkillMatchDto> candidateMatches;
}

