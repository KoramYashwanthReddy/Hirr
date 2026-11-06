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
public class ProjectChangeDto {

    private String projectName;
    private String baselineRole;
    private String comparisonRole;
    private String baselineDescription;
    private String comparisonDescription;
    private String baselineSkills;
    private String comparisonSkills;
    private ChangeCategory changeCategory;
    private String provenanceNote;
}

