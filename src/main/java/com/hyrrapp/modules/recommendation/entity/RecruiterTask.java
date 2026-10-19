package com.hyrrapp.modules.recommendation.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.recommendation.enums.HiringActionCategory;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.HiringActionStatus;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "recruiter_tasks",
        indexes = {
                @Index(name = "idx_recruiter_tasks_company_status", columnList = "company_id, status"),
                @Index(name = "idx_recruiter_tasks_recruiter_status", columnList = "recruiter_id, status, created_at"),
                @Index(name = "idx_recruiter_tasks_job_id", columnList = "job_id"),
                @Index(name = "idx_recruiter_tasks_app_id", columnList = "application_id"),
                @Index(name = "idx_recruiter_tasks_due_date", columnList = "due_date")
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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recruiter_id", nullable = false)
    private User recruiter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id")
    private JobPosting job;

    @Column(name = "application_id")
    private Long applicationId;

    @Column(name = "candidate_name", length = 150)
    private String candidateName;

    @Column(nullable = false, length = 255)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private HiringActionPriority priority = HiringActionPriority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private HiringActionStatus status = HiringActionStatus.RECOMMENDED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private HiringActionCategory category = HiringActionCategory.GENERAL_HIRING_TASK;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(length = 2000)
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
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = HiringActionStatus.RECOMMENDED;
        }
        if (this.priority == null) {
            this.priority = HiringActionPriority.MEDIUM;
        }
        if (this.category == null) {
            this.category = HiringActionCategory.GENERAL_HIRING_TASK;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
