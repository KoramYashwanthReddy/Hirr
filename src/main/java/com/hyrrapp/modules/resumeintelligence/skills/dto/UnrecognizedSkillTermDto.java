package com.hyrrapp.modules.resumeintelligence.skills.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnrecognizedSkillTermDto {

    private String originalTerm;
    private String normalizedTerm;
    private String sourceSection;
    private Integer sourceLine;
    private int occurrences;
    private String notes;
}

