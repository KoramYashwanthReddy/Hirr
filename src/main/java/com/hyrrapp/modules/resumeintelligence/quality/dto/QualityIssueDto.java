package com.hyrrapp.modules.resumeintelligence.quality.dto;

import com.hyrrapp.modules.resumeintelligence.quality.enums.AssessmentCategory;
import com.hyrrapp.modules.resumeintelligence.quality.enums.AssessmentSeverity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityIssueDto {
    private String ruleCode;
    private AssessmentCategory category;
    private String categoryDisplayName;
    private AssessmentSeverity severity;
    private String title;
    private String message;
    private String recommendation;
    private String affectedSection;
    private String affectedRecordId;
    private boolean userActionable;
}

