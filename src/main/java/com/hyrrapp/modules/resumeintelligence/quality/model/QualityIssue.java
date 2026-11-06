package com.hyrrapp.modules.resumeintelligence.quality.model;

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
public class QualityIssue {
    private String ruleCode;
    private AssessmentCategory category;
    private AssessmentSeverity severity;
    private String title;
    private String message;
    private String recommendation;
    private String affectedSection;
    private String affectedRecordId;
    private boolean userActionable;
}

