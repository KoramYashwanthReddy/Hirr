package com.hyrrapp.modules.recruitment.entity;

import com.hyrrapp.modules.recruitment.enums.CriterionRuleType;
import com.hyrrapp.modules.recruitment.enums.ScreeningCriterionCategory;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "job_screening_criterion_items",
        indexes = {
                @Index(name = "idx_jsci_criteria_id", columnList = "criteria_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobScreeningCriterionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criteria_id", nullable = false)
    private JobScreeningCriteria criteria;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    private ScreeningCriterionCategory category;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "evaluation_instructions", length = 2000)
    private String evaluationInstructions;

    @Column(name = "is_required", nullable = false)
    @Builder.Default
    private Boolean isRequired = false;

    @Column(name = "weight", nullable = false)
    @Builder.Default
    private Integer weight = 20;

    @Column(name = "min_score", nullable = false)
    @Builder.Default
    private Integer minScore = 1;

    @Column(name = "max_score", nullable = false)
    @Builder.Default
    private Integer maxScore = 5;

    @Enumerated(EnumType.STRING)
    @Column(name = "rule_type", nullable = false, length = 50)
    @Builder.Default
    private CriterionRuleType ruleType = CriterionRuleType.RATING_SCALE;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;
}
