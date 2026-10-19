package com.hyrrapp.modules.preference.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(
        name = "user_preferences",
        indexes = {
                @Index(name = "idx_user_pref_user_id", columnList = "user_id", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
    private User user;

    @Column(name = "timezone", nullable = false, length = 64)
    @Builder.Default
    private String timezone = "UTC";

    @Column(name = "locale", nullable = false, length = 16)
    @Builder.Default
    private String locale = "en-US";

    @Enumerated(EnumType.STRING)
    @Column(name = "date_format", nullable = false, length = 20)
    @Builder.Default
    private DateFormat dateFormat = DateFormat.YYYY_MM_DD;

    @Enumerated(EnumType.STRING)
    @Column(name = "time_format", nullable = false, length = 20)
    @Builder.Default
    private TimeFormat timeFormat = TimeFormat.TWENTY_FOUR_HOUR;

    @Enumerated(EnumType.STRING)
    @Column(name = "week_start_day", nullable = false, length = 20)
    @Builder.Default
    private WeekStartDay weekStartDay = WeekStartDay.MONDAY;

    @Column(name = "notifications_enabled", nullable = false)
    @Builder.Default
    private boolean notificationsEnabled = true;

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

    @Column(name = "email_enabled", nullable = false)
    @Builder.Default
    private boolean emailEnabled = true;

    @Column(name = "application_email_enabled", nullable = false)
    @Builder.Default
    private boolean applicationEmailEnabled = true;

    @Column(name = "application_status_email_enabled", nullable = false)
    @Builder.Default
    private boolean applicationStatusEmailEnabled = true;

    @Column(name = "interview_email_enabled", nullable = false)
    @Builder.Default
    private boolean interviewEmailEnabled = true;

    @Column(name = "interview_reminder_email_enabled", nullable = false)
    @Builder.Default
    private boolean interviewReminderEmailEnabled = true;

    @Column(name = "general_email_enabled", nullable = false)
    @Builder.Default
    private boolean generalEmailEnabled = true;

    @Column(name = "realtime_enabled", nullable = false)
    @Builder.Default
    private boolean realtimeEnabled = true;

    @Column(name = "calendar_sync_enabled", nullable = false)
    @Builder.Default
    private boolean calendarSyncEnabled = true;

    @Column(name = "interview_calendar_sync_enabled", nullable = false)
    @Builder.Default
    private boolean interviewCalendarSyncEnabled = true;

    @Column(name = "quiet_hours_enabled", nullable = false)
    @Builder.Default
    private boolean quietHoursEnabled = false;

    @Column(name = "quiet_hours_start")
    private LocalTime quietHoursStart;

    @Column(name = "quiet_hours_end")
    private LocalTime quietHoursEnd;

    @Column(name = "interview_reminders_enabled", nullable = false)
    @Builder.Default
    private boolean interviewRemindersEnabled = true;

    @Column(name = "reminder_lead_minutes", nullable = false)
    @Builder.Default
    private Integer reminderLeadMinutes = 1440;

    @Column(name = "digest_enabled", nullable = false)
    @Builder.Default
    private boolean digestEnabled = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "digest_frequency", nullable = false, length = 20)
    @Builder.Default
    private DigestFrequency digestFrequency = DigestFrequency.NONE;

    @Column(name = "demo_gender", length = 30)
    private String demoGender;

    @Column(name = "demo_disability", length = 30)
    private String demoDisability;

    @Column(name = "identity_verified")
    @Builder.Default
    private boolean identityVerified = false;

    @Column(name = "work_email_verified")
    @Builder.Default
    private boolean workEmailVerified = true;

    @Column(name = "theme_mode", length = 20)
    @Builder.Default
    private String themeMode = "off";

    @Column(name = "sound_effects_enabled")
    @Builder.Default
    private boolean soundEffectsEnabled = true;

    @Column(name = "profile_photo_visibility", length = 30)
    @Builder.Default
    private String profilePhotoVisibility = "all";

    @Column(name = "preferred_feed_view", length = 30)
    @Builder.Default
    private String preferredFeedView = "relevant";

    @Column(name = "unfollowed_people", length = 2000)
    private String unfollowedPeople;

    @Column(name = "contacts_sync_enabled")
    @Builder.Default
    private boolean contactsSyncEnabled = false;

    @Column(name = "subscription_type", length = 30)
    @Builder.Default
    private String subscriptionType = "FREE";

    @Column(name = "microsoft_connected")
    @Builder.Default
    private boolean microsoftConnected = false;

    @Column(name = "hibernated")
    @Builder.Default
    private boolean hibernated = false;

    @Column(name = "hibernate_reason", length = 255)
    private String hibernateReason;

    @Column(name = "hibernate_feedback", length = 1000)
    private String hibernateFeedback;

    @Column(name = "active_company_id")
    private Long activeCompanyId;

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
