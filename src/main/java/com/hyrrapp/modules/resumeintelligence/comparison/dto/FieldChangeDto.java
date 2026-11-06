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
public class FieldChangeDto {

    private String fieldName;
    private String fieldLabel;
    private String baselineValue;
    private String comparisonValue;
    private ChangeCategory changeCategory;
    private String provenanceNote;
}

