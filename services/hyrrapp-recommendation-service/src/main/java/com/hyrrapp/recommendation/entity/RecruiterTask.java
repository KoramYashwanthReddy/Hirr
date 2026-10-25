package com.hyrrapp.recommendation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "recruiter_tasks",
        indexes = {
                @Index(name = "idx_recruiter_tasks_comp_status", columnList = "company_id, status"),
                @Index(name = "idx_recruiter_tasks_rec_status", columnList = "recruiter_id, status"),
                @Index(name = "idx_recruiter_tasks_job", columnList = "job_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruiterTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "recruiter_id", nullable = false)
    private Long recruiterId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "application_id")
    private Long applicationId;

    @Column(name = "candidate_name", length = 150)
    private String candidateName;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "priority", nullable = false, length = 30)
    @Builder.Default
    private String priority = "MEDIUM";

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "RECOMMENDED";

    @Column(name = "category", nullable = false, length = 50)
    @Builder.Default
    private String category = "GENERAL_HIRING_TASK";

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "action_url", length = 500)
    private String actionUrl;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.priority == null) this.priority = "MEDIUM";
        if (this.status == null) this.status = "RECOMMENDED";
        if (this.category == null) this.category = "GENERAL_HIRING_TASK";
    }

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
