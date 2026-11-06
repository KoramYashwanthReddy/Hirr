package com.hyrrapp.modules.resumeintelligence.comparison.dto;

import com.hyrrapp.modules.resumeintelligence.comparison.enums.ChangeCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EducationChangeDto {

    private String institution;
    private String baselineDegree;
    private String comparisonDegree;
    private String baselineFieldOfStudy;
    private String comparisonFieldOfStudy;
    private String baselineDates;
    private String comparisonDates;
    private String baselineGrade;
    private String comparisonGrade;
    private ChangeCategory changeCategory;

    @Builder.Default
    private List<FieldChangeDto> fieldChanges = new ArrayList<>();

    private String provenanceNote;
}

