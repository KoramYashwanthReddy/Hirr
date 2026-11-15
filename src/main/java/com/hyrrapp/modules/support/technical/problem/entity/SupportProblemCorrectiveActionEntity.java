package com.hyrrapp.modules.support.technical.problem.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_problem_corrective_actions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_spca_action_reference", columnNames = {"action_reference"})
        },
        indexes = {
                @Index(name = "idx_spca_problem_id_ca", columnList = "problem_id"),
                @Index(name = "idx_spca_status", columnList = "status"),
                @Index(name = "idx_spca_handoff", columnList = "related_handoff_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportProblemCorrectiveActionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "action_id")
    private Long actionId;

    @Column(name = "action_reference", nullable = false, unique = true, length = 64)
    private String actionReference;

    @Column(name = "problem_id", nullable = false)
    private Long problemId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "category", nullable = false, length = 64)
    @Builder.Default
    private String category = "CODE_CHANGE";

    @Column(name = "owner_id", length = 128)
    private String ownerId;

    @Column(name = "owner_name", length = 128)
    private String ownerName;

    @Column(name = "responsible_team", length = 128)
    private String responsibleTeam;

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "HIGH";

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "PROPOSED";

    @Column(name = "target_date")
    private LocalDate targetDate;

    @Column(name = "related_handoff_id", length = 64)
    private String relatedHandoffId;

    @Column(name = "blockers", columnDefinition = "TEXT")
    private String blockers;

    @Column(name = "completion_notes", columnDefinition = "TEXT")
    private String completionNotes;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
