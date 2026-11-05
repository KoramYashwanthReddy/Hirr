package com.hyrrapp.notification.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "notification_preferences",
        indexes = {
                @Index(name = "idx_notification_pref_user_id", columnList = "user_id", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "user_email")
    private String userEmail;

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private boolean enabled = true;

    @Column(name = "application_notifications_enabled", nullable = false)
    @Builder.Default
    private boolean applicationNotificationsEnabled = true;

    @Column(name = "application_status_notifications_enabled", nullable = false)
    @Builder.Default
    private boolean applicationStatusNotificationsEnabled = true;

    @Column(name = "interview_notifications_enabled", nullable = false)
    @Builder.Default
    private boolean interviewNotificationsEnabled = true;

    @Column(name = "interview_reminder_notifications_enabled", nullable = false)
    @Builder.Default
    private boolean interviewReminderNotificationsEnabled = true;

    @Column(name = "general_notifications_enabled", nullable = false)
    @Builder.Default
    private boolean generalNotificationsEnabled = true;

    @Column(name = "email_notifications_enabled", nullable = false)
    @Builder.Default
    private boolean emailNotificationsEnabled = true;

    @Column(name = "in_app_notifications_enabled", nullable = false)
    @Builder.Default
    private boolean inAppNotificationsEnabled = true;

    @Column(name = "verification_notifications_enabled", nullable = false)
    @Builder.Default
    private boolean verificationNotificationsEnabled = true;

    @Column(name = "deadline_reminder_notifications_enabled", nullable = false)
    @Builder.Default
    private boolean deadlineReminderNotificationsEnabled = true;

    @Column(name = "calendar_event_notifications_enabled", nullable = false)
    @Builder.Default
    private boolean calendarEventNotificationsEnabled = true;

    @Column(name = "calendar_reminder_notifications_enabled", nullable = false)
    @Builder.Default
    private boolean calendarReminderNotificationsEnabled = true;

    @Column(name = "calendar_reminder_lead_time_minutes", nullable = false)
    @Builder.Default
    private int calendarReminderLeadTimeMinutes = 15;

    @Column(name = "quiet_hours_enabled", nullable = false)
    @Builder.Default
    private boolean quietHoursEnabled = false;

    @Column(name = "quiet_hours_start", length = 10)
    @Builder.Default
    private String quietHoursStart = "22:00";

    @Column(name = "quiet_hours_end", length = 10)
    @Builder.Default
    private String quietHoursEnd = "08:00";

    @Column(name = "timezone", length = 60)
    @Builder.Default
    private String timezone = "UTC";

    @Column(name = "digest_enabled", nullable = false)
    @Builder.Default
    private boolean digestEnabled = false;

    @Column(name = "digest_frequency", length = 20)
    @Builder.Default
    private String digestFrequency = "DAILY";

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
