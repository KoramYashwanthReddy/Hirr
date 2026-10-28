package com.hyrrapp.modules.recruitment.entity;

import com.hyrrapp.modules.recruitment.enums.RecruitmentTaskType;
import com.hyrrapp.modules.recruitment.enums.TaskAssignmentStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "recruitment_task_assignments",
        indexes = {
                @Index(name = "idx_rta_app_id", columnList = "application_id"),
                @Index(name = "idx_rta_assignee_id", columnList = "assignee_id"),
                @Index(name = "idx_rta_company_id", columnList = "company_id"),
                @Index(name = "idx_rta_status", columnList = "status"),
                @Index(name = "idx_rta_due_at", columnList = "due_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentTaskAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "assignee_id", nullable = false)
    private Long assigneeId;

    @Column(name = "assignee_name", length = 150)
    private String assigneeName;

    @Column(name = "assignee_role", nullable = false, length = 50)
    private String assigneeRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_type", nullable = false, length = 50)
    private RecruitmentTaskType taskType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private TaskAssignmentStatus status = TaskAssignmentStatus.PENDING;

    @Column(name = "due_at")
    private LocalDateTime dueAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "assigned_by_user_id")
    private Long assignedByUserId;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) this.status = TaskAssignmentStatus.PENDING;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
