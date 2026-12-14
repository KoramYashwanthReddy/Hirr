package com.hyrrapp.modules.interview.entity;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "interviews",
        indexes = {
                @Index(name = "idx_interviews_application_id", columnList = "application_id"),
                @Index(name = "idx_interviews_company_id", columnList = "company_id"),
                @Index(name = "idx_interviews_comp_status", columnList = "company_id, status"),
                @Index(name = "idx_interviews_comp_scheduled", columnList = "company_id, scheduled_at"),
                @Index(name = "idx_interviews_scheduled_at", columnList = "scheduled_at"),
                @Index(name = "idx_interviews_status", columnList = "status"),
                @Index(name = "idx_interviews_app_scheduled", columnList = "application_id, scheduled_at"),
                @Index(name = "idx_interviews_status_scheduled", columnList = "status, scheduled_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Interview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "application_id", nullable = false)
    private JobApplication application;

    @Column(name = "application_id", insertable = false, updatable = false, nullable = false)
    private Long applicationId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "plan_id")
    private Long planId;

    @Column(name = "plan_round_id")
    private Long planRoundId;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 1L;

    public Long getApplicationId() {
        if (this.applicationId != null) {
            return this.applicationId;
        }
        return this.application != null ? this.application.getId() : null;
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "round", nullable = false, length = 30)
    private InterviewRound round;

    @Enumerated(EnumType.STRING)
    @Column(name = "interview_type", nullable = false, length = 30)
    private InterviewType interviewType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private InterviewStatus status = InterviewStatus.SCHEDULED;

    @Column(name = "scheduled_at", nullable = false)
    private LocalDateTime scheduledAt;

    @Column(name = "evaluation_deadline_at")
    private LocalDateTime evaluationDeadlineAt;

    @Column(name = "reminder_sent_count", nullable = false)
    @Builder.Default
    private Integer reminderSentCount = 0;

    @Column(name = "last_reminded_at")
    private LocalDateTime lastRemindedAt;

    @Column(name = "reschedule_count", nullable = false)
    @Builder.Default
    private Integer rescheduleCount = 0;

    @Column(name = "last_rescheduled_at")
    private LocalDateTime lastRescheduledAt;

    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes;

    @Column(name = "timezone", length = 50)
    @Builder.Default
    private String timezone = "UTC";

    @Column(name = "cancellation_reason", length = 1000)
    private String cancellationReason;

    @Column(name = "location", length = 500)
    private String location;

    @Column(name = "meeting_link", length = 1000)
    private String meetingLink;

    @Enumerated(EnumType.STRING)
    @Column(name = "meeting_mode", length = 30)
    private com.hyrrapp.modules.calendar.entity.MeetingMode meetingMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "meeting_provider", length = 50)
    private com.hyrrapp.modules.calendar.entity.MeetingProvider meetingProvider;

    @Enumerated(EnumType.STRING)
    @Column(name = "meeting_status", length = 30)
    private com.hyrrapp.modules.calendar.entity.MeetingStatus meetingStatus;

    @Column(name = "conference_id", length = 255)
    private String conferenceId;

    @Column(name = "dial_in_number", length = 100)
    private String dialInNumber;

    @Column(name = "dial_in_pin", length = 50)
    private String dialInPin;

    @Column(name = "meeting_instructions", length = 1000)
    private String meetingInstructions;

    @Column(name = "provider_error", length = 1000)
    private String providerError;

    @Column(name = "interviewer_name", length = 150)
    private String interviewerName;

    @Column(name = "interviewer_email", length = 150)
    private String interviewerEmail;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interviewer_id")
    private User interviewer;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "interview_title", length = 200)
    private String interviewTitle;

    @Column(name = "stage", length = 100)
    private String stage;

    @Column(name = "meeting_platform", length = 100)
    private String meetingPlatform;

    @Column(name = "description", length = 2000)
    private String description;

    @Column(name = "key_focus_areas", length = 2000)
    private String keyFocusAreas;

    @Column(name = "additional_interviewers_json", length = 2000)
    private String additionalInterviewersJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "interview", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<InterviewStatusHistory> statusHistory = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = InterviewStatus.SCHEDULED;
        }
        if (this.reminderSentCount == null) {
            this.reminderSentCount = 0;
        }
        if (this.rescheduleCount == null) {
            this.rescheduleCount = 0;
        }
        if (this.evaluationDeadlineAt == null && this.scheduledAt != null) {
            this.evaluationDeadlineAt = this.scheduledAt.plusHours(24);
        }
        if (this.companyId == null && this.application != null) {
            this.companyId = this.application.getCompanyId();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
