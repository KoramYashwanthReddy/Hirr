package com.hyrrapp.modules.interview.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.interview.enums.AssignmentStatus;
import com.hyrrapp.modules.interview.enums.InterviewerAssignmentRole;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "interview_assignments",
        indexes = {
                @Index(name = "idx_interview_assign_interview_id", columnList = "interview_id"),
                @Index(name = "idx_interview_assign_interviewer_id", columnList = "interviewer_id"),
                @Index(name = "idx_interview_assign_company_id", columnList = "company_id"),
                @Index(name = "idx_interview_assign_unique", columnList = "interview_id, interviewer_id", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @Column(name = "interview_id", insertable = false, updatable = false)
    private Long interviewId;

    public Long getInterviewId() {
        if (this.interviewId != null) {
            return this.interviewId;
        }
        return this.interview != null ? this.interview.getId() : null;
    }

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interviewer_id", nullable = false)
    private User interviewer;

    @Column(name = "interviewer_id", insertable = false, updatable = false)
    private Long interviewerId;

    public Long getInterviewerId() {
        if (this.interviewerId != null) {
            return this.interviewerId;
        }
        return this.interviewer != null ? this.interviewer.getId() : null;
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    @Builder.Default
    private InterviewerAssignmentRole role = InterviewerAssignmentRole.PANEL_MEMBER;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private AssignmentStatus status = AssignmentStatus.ASSIGNED;

    @Column(name = "assigned_by_user_id")
    private Long assignedByUserId;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "reassignment_reason", length = 1000)
    private String reassignmentReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = AssignmentStatus.ASSIGNED;
        }
        if (this.role == null) {
            this.role = InterviewerAssignmentRole.PANEL_MEMBER;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

