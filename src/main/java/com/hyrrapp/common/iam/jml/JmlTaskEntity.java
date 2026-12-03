package com.hyrrapp.common.iam.jml;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.jml.JmlModels.JmlTaskStatus;
import static com.hyrrapp.common.iam.jml.JmlModels.JmlTaskType;

@Entity
@Table(name = "iam_jml_provisioning_tasks", uniqueConstraints = @UniqueConstraint(
        name = "uk_jml_task_unique", columnNames = {"case_id", "task_order", "task_type", "target_identifier"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JmlTaskEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "case_id", nullable = false) private Long caseId;
    @Column(name = "task_order", nullable = false) private int taskOrder;
    @Enumerated(EnumType.STRING) @Column(name = "task_type", nullable = false, length = 40) private JmlTaskType taskType;
    @Column(name = "target_identifier", nullable = false, length = 180) private String targetIdentifier;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) @Builder.Default private JmlTaskStatus status = JmlTaskStatus.PENDING;
    @Column(name = "attempt_count", nullable = false) @Builder.Default private int attemptCount = 0;
    @Column(name = "max_attempts", nullable = false) @Builder.Default private int maxAttempts = 3;
    @Column(name = "last_error", length = 500) private String lastError;
    @Column(name = "executed_at") private Instant executedAt;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
