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
public class LanguageChangeDto {

    private String language;
    private String baselineProficiency;
    private String comparisonProficiency;
    private ChangeCategory changeCategory;
    private String provenanceNote;
}

