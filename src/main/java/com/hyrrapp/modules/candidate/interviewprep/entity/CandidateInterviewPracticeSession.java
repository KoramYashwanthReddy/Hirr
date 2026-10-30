package com.hyrrapp.modules.candidate.interviewprep.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.interview.entity.Interview;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "candidate_interview_practice_sessions",
        indexes = {
                @Index(name = "idx_cips_candidate_date", columnList = "candidate_user_id, session_date DESC"),
                @Index(name = "idx_cips_plan", columnList = "plan_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateInterviewPracticeSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_user_id", nullable = false)
    private User candidateUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id")
    private CandidateInterviewPrepPlan plan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interview_id")
    private Interview interview;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "practice_category", nullable = false, length = 64)
    @Builder.Default
    private PracticeCategory practiceCategory = PracticeCategory.GENERAL_REVISION;

    @Column(name = "session_date", nullable = false)
    @Builder.Default
    private Instant sessionDate = Instant.now();

    @Column(name = "duration_minutes", nullable = false)
    @Builder.Default
    private int durationMinutes = 30;

    @Column(name = "topics_practiced", columnDefinition = "TEXT")
    private String topicsPracticed;

    @Column(name = "personal_reflection", columnDefinition = "TEXT")
    private String personalReflection;

    @Column(name = "self_reported_confidence", length = 32)
    @Builder.Default
    private String selfReportedConfidence = "MEDIUM";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.sessionDate == null) {
            this.sessionDate = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}

