package com.hyrrapp.modules.recruitment.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "application_screening_item_assessments",
        indexes = {
                @Index(name = "idx_asia_assessment_id", columnList = "assessment_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplicationScreeningItemAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private ApplicationScreeningAssessment assessment;

    @Column(name = "criterion_item_id")
    private Long criterionItemId;

    @Column(name = "criterion_name", nullable = false, length = 200)
    private String criterionName;

    @Column(name = "category", length = 50)
    private String category;

    @Column(name = "score")
    private Integer score;

    @Column(name = "passed", nullable = false)
    @Builder.Default
    private Boolean passed = true;

    @Column(name = "notes", length = 2000)
    private String notes;
}
