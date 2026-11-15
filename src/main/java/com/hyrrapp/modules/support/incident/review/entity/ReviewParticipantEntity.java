package com.hyrrapp.modules.support.incident.review.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "review_participants",
        indexes = {
                @Index(name = "idx_rp_review_id", columnList = "review_id"),
                @Index(name = "idx_rp_user_id", columnList = "user_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewParticipantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_id", nullable = false)
    private Long reviewId;

    @Column(name = "review_reference", length = 64)
    private String reviewReference;

    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    @Column(name = "user_name", length = 255)
    private String userName;

    @Column(name = "user_email", length = 255)
    private String userEmail;

    @Column(name = "department", length = 128)
    private String department;

    @Column(name = "participant_role", nullable = false, length = 64)
    @Builder.Default
    private String participantRole = "SUBJECT_MATTER_EXPERT";

    @Column(name = "assigned_responsibilities", columnDefinition = "TEXT")
    private String assignedResponsibilities;

    @Column(name = "is_attended_meeting", nullable = false)
    @Builder.Default
    private Boolean isAttendedMeeting = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Aliases
    public String getParticipantName() {
        return userName;
    }

    public void setParticipantName(String name) {
        this.userName = name;
    }

    public String getParticipantEmail() {
        return userEmail;
    }

    public void setParticipantEmail(String email) {
        this.userEmail = email;
    }

    public String getRoleName() {
        return participantRole;
    }

    public void setRoleName(String role) {
        this.participantRole = role;
    }

    public String getContributionNotes() {
        return assignedResponsibilities;
    }

    public void setContributionNotes(String notes) {
        this.assignedResponsibilities = notes;
    }

    public Boolean getAttendedReviewMeeting() {
        return isAttendedMeeting;
    }

    public void setAttendedReviewMeeting(Boolean attended) {
        this.isAttendedMeeting = attended;
    }
}
