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
public class EmploymentChangeDto {

    private String recordIdentifier;
    private String companyName;
    private String baselineJobTitle;
    private String comparisonJobTitle;
    private String baselineDates;
    private String comparisonDates;
    private Boolean baselineIsCurrent;
    private Boolean comparisonIsCurrent;
    private ChangeCategory changeCategory;
    private String baselineDescription;
    private String comparisonDescription;

    @Builder.Default
    private List<FieldChangeDto> fieldChanges = new ArrayList<>();

    private String provenanceNote;
}

