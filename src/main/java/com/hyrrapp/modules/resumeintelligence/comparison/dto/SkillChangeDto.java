package com.hyrrapp.modules.resumeintelligence.comparison.dto;

import com.hyrrapp.modules.resumeintelligence.comparison.enums.ChangeCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillChangeDto {

    private Long canonicalSkillId;
    private String skillName;
    private String category;
    private ChangeCategory changeCategory;
    private Double baselineConfidence;
    private Double comparisonConfidence;
    private String sourceSection;
    private String provenanceNote;
}

