package com.hyrrapp.modules.calendar.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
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
        name = "calendar_connections",
        indexes = {
                @Index(name = "idx_cal_conn_user_id", columnList = "user_id"),
                @Index(name = "idx_cal_conn_user_provider", columnList = "user_id, provider"),
                @Index(name = "idx_cal_conn_user_status", columnList = "user_id, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalendarConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 30)
    private CalendarProvider provider;

    @Column(name = "provider_account_id", length = 255)
    private String providerAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private CalendarConnectionStatus status = CalendarConnectionStatus.CONNECTED;

    @Column(name = "access_token", columnDefinition = "TEXT")
    private String accessToken;

    @Column(name = "refresh_token", columnDefinition = "TEXT")
    private String refreshToken;

    @Column(name = "token_expires_at")
    private LocalDateTime tokenExpiresAt;

    @Column(name = "selected_calendar_id", length = 255)
    @Builder.Default
    private String selectedCalendarId = "primary";

    @Column(name = "selected_calendar_name", length = 255)
    @Builder.Default
    private String selectedCalendarName = "Primary Calendar";

    @Column(name = "last_synced_at")
    private LocalDateTime lastSyncedAt;

    @Column(name = "sync_enabled", nullable = false)
    @Builder.Default
    private Boolean syncEnabled = true;

    @Column(name = "inbound_sync_enabled", nullable = false)
    @Builder.Default
    private Boolean inboundSyncEnabled = false;

    @Column(name = "sync_interval_minutes")
    @Builder.Default
    private Integer syncIntervalMinutes = 30;

    @Column(name = "last_sync_error", length = 1000)
    private String lastSyncError;

    @Column(name = "last_sync_attempt_at")
    private LocalDateTime lastSyncAttemptAt;

    @Column(name = "last_sync_error_category", length = 100)
    private String lastSyncErrorCategory;

    @Column(name = "granted_scopes", length = 500)
    private String grantedScopes;

    @Column(name = "sync_cursor", length = 500)
    private String syncCursor;

    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Transient
    public Long getUserId() {
        return user != null ? user.getId() : null;
    }

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "calendarConnection", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ExternalCalendarEvent> externalEvents = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = CalendarConnectionStatus.CONNECTED;
        }
        if (this.syncEnabled == null) {
            this.syncEnabled = true;
        }
        if (this.inboundSyncEnabled == null) {
            this.inboundSyncEnabled = false;
        }
        if (this.syncIntervalMinutes == null) {
            this.syncIntervalMinutes = 30;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
