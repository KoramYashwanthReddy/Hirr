package com.hyrrapp.modules.interview.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "interview_evaluation_drafts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_interview_eval_draft", columnNames = {"interview_id", "interviewer_id"})
        },
        indexes = {
                @Index(name = "idx_interview_eval_draft_interview", columnList = "interview_id"),
                @Index(name = "idx_interview_eval_draft_interviewer", columnList = "interviewer_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewEvaluationDraft {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interviewer_id", nullable = false)
    private User interviewer;

    @Column(name = "draft_data_json", nullable = false, columnDefinition = "TEXT")
    private String draftDataJson;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
