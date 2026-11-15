package com.hyrrapp.modules.support.notification.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalTime;

@Entity
@Table(name = "support_notification_preferences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationPreferenceEntity {

    @Id
    @Column(name = "preference_id", length = 64)
    private String preferenceId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "category", length = 64, nullable = false)
    private String category;

    @Column(name = "channel_in_app", nullable = false)
    private Boolean channelInApp;

    @Column(name = "channel_email", nullable = false)
    private Boolean channelEmail;

    @Column(name = "quiet_hours_enabled", nullable = false)
    private Boolean quietHoursEnabled;

    @Column(name = "quiet_hours_start")
    private LocalTime quietHoursStart;

    @Column(name = "quiet_hours_end")
    private LocalTime quietHoursEnd;

    @Column(name = "timezone", length = 64)
    private String timezone;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    public void onPrePersist() {
        if (updatedAt == null) updatedAt = Instant.now();
        if (channelInApp == null) channelInApp = true;
        if (channelEmail == null) channelEmail = true;
        if (quietHoursEnabled == null) quietHoursEnabled = false;
        if (timezone == null) timezone = "UTC";
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = Instant.now();
    }
}

