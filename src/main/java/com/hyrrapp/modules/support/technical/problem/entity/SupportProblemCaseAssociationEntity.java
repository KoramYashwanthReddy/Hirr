package com.hyrrapp.modules.support.technical.problem.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_problem_case_associations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_spca_association_id", columnNames = {"association_id"}),
                @UniqueConstraint(name = "uk_spca_problem_case", columnNames = {"problem_id", "case_id"})
        },
        indexes = {
                @Index(name = "idx_spca_problem_id", columnList = "problem_id"),
                @Index(name = "idx_spca_case_id", columnList = "case_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportProblemCaseAssociationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "association_id", nullable = false, unique = true, length = 64)
    private String associationId;

    @Column(name = "problem_id", nullable = false)
    private Long problemId;

    @Column(name = "case_id", nullable = false, length = 64)
    private String caseId;

    @Column(name = "case_reference", length = 64)
    private String caseReference;

    @Column(name = "case_title", length = 255)
    private String caseTitle;

    @Column(name = "relationship_type", nullable = false, length = 64)
    @Builder.Default
    private String relationshipType = "SYMPTOM_OF";

    @Column(name = "rationale", columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "associated_by_id", length = 128)
    private String associatedById;

    @Column(name = "associated_by_name", length = 128)
    private String associatedByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
