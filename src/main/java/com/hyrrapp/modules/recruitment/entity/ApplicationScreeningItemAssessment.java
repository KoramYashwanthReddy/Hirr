package com.hyrrapp.modules.recruitment.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

    @JsonIgnore
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "criterion_snapshot", nullable = false, columnDefinition = "jsonb default '{}'::jsonb")
    @Builder.Default
    private JsonNode criterionSnapshot = JsonNodeFactory.instance.objectNode();

    @PrePersist
    protected void initializeSnapshot() {
        if (criterionSnapshot == null) criterionSnapshot = JsonNodeFactory.instance.objectNode();
    }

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
