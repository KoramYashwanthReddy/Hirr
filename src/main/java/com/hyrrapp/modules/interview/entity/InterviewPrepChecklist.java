package com.hyrrapp.modules.interview.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "interview_prep_checklists",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_prep_checklist_interview_interviewer", columnNames = {"interview_id", "interviewer_id"})
        },
        indexes = {
                @Index(name = "idx_interview_prep_interview_id", columnList = "interview_id"),
                @Index(name = "idx_interview_prep_interviewer_completed", columnList = "interviewer_id, completed")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewPrepChecklist {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interviewer_id", nullable = false)
    private User interviewer;

    @Column(name = "reviewed_candidate_profile", nullable = false)
    @Builder.Default
    private boolean reviewedCandidateProfile = false;

    @Column(name = "reviewed_job_requirements", nullable = false)
    @Builder.Default
    private boolean reviewedJobRequirements = false;

    @Column(name = "reviewed_questions", nullable = false)
    @Builder.Default
    private boolean reviewedQuestions = false;

    @Column(name = "reviewed_rubric", nullable = false)
    @Builder.Default
    private boolean reviewedRubric = false;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "completed", nullable = false)
    @Builder.Default
    private boolean completed = false;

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
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
