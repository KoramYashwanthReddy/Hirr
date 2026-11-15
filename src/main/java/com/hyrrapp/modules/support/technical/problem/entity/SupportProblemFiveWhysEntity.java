package com.hyrrapp.modules.support.technical.problem.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_problem_five_whys",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_spfw_step_id", columnNames = {"step_id"}),
                @UniqueConstraint(name = "uk_spfw_problem_order", columnNames = {"problem_id", "why_order"})
        },
        indexes = {
                @Index(name = "idx_spfw_problem_id", columnList = "problem_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportProblemFiveWhysEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "step_id", nullable = false, unique = true, length = 64)
    private String stepId;

    @Column(name = "problem_id", nullable = false)
    private Long problemId;

    @Column(name = "why_order", nullable = false)
    private Integer whyOrder;

    @Column(name = "question", nullable = false, length = 500)
    private String question;

    @Column(name = "answer", nullable = false, columnDefinition = "TEXT")
    private String answer;

    @Column(name = "evidence_reference_id", length = 128)
    private String evidenceReferenceId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
