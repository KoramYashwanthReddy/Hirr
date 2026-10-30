package com.hyrrapp.modules.candidate.interviewprep.entity;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import com.hyrrapp.modules.interview.entity.Interview;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "candidate_interview_prep_plans",
        indexes = {
                @Index(name = "idx_cipp_candidate_status", columnList = "candidate_user_id, status"),
                @Index(name = "idx_cipp_interview", columnList = "interview_id"),
                @Index(name = "idx_cipp_application", columnList = "job_application_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateInterviewPrepPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_user_id", nullable = false)
    private User candidateUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_application_id")
    private JobApplication jobApplication;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interview_id")
    private Interview interview;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private ApplicationPriorityLevel priority = ApplicationPriorityLevel.NORMAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private PrepPlanStatus status = PrepPlanStatus.IN_PROGRESS;

    @Column(name = "target_completion_date")
    private Instant targetCompletionDate;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "template_applied", length = 128)
    private String templateApplied;

    @OneToMany(mappedBy = "plan", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder ASC, id ASC")
    @Builder.Default
    private List<CandidateInterviewPrepChecklistItem> checklistItems = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = PrepPlanStatus.IN_PROGRESS;
        }
        if (this.priority == null) {
            this.priority = ApplicationPriorityLevel.NORMAL;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}

