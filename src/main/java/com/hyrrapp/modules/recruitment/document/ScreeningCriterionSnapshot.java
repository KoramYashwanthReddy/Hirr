package com.hyrrapp.modules.recruitment.document;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.hyrrapp.modules.recruitment.enums.CriterionRuleType;
import com.hyrrapp.modules.recruitment.enums.ScreeningCriterionCategory;
import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ScreeningCriterionSnapshot {
    private Long id;
    @JsonIgnore private ScreeningCriteriaSnapshot criteria;
    private String name;
    private ScreeningCriterionCategory category;
    private String description;
    private String evaluationInstructions;
    @Builder.Default private Boolean isRequired = false;
    @Builder.Default private Integer weight = 20;
    @Builder.Default private Integer minScore = 1;
    @Builder.Default private Integer maxScore = 5;
    @Builder.Default private CriterionRuleType ruleType = CriterionRuleType.RATING_SCALE;
    @Builder.Default private Integer displayOrder = 0;
}
