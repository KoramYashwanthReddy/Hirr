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
public class CertificationChangeDto {

    private String name;
    private String baselineIssuer;
    private String comparisonIssuer;
    private String baselineIssueDate;
    private String comparisonIssueDate;
    private String baselineExpiryDate;
    private String comparisonExpiryDate;
    private ChangeCategory changeCategory;
    private String provenanceNote;
}

