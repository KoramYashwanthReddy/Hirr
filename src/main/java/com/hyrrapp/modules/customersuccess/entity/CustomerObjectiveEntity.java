package com.hyrrapp.modules.customersuccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cs_customer_objectives")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerObjectiveEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "objective_id", nullable = false, unique = true, length = 64)
    private String objectiveId;

    @Column(name = "relationship_id", nullable = false, length = 64)
    private String relationshipId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "NOT_STARTED"; // NOT_STARTED, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "NORMAL"; // LOW, NORMAL, HIGH, CRITICAL

    @Column(name = "target_date")
    private LocalDateTime targetDate;

    @Column(name = "assigned_owner_id")
    private Long assignedOwnerId;

    @Column(name = "assigned_owner_name", length = 128)
    private String assignedOwnerName;

    @Column(name = "completion_notes", columnDefinition = "TEXT")
    private String completionNotes;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_by_id", nullable = false)
    private Long createdById;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

