package com.hyrrapp.modules.calendar.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.interview.entity.Interview;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "external_calendar_events",
        indexes = {
                @Index(name = "idx_ext_cal_events_user_interview", columnList = "user_id, interview_id"),
                @Index(name = "idx_ext_cal_events_user_event", columnList = "user_id, event_id"),
                @Index(name = "idx_ext_cal_events_conn_event", columnList = "calendar_connection_id, external_event_id"),
                @Index(name = "idx_ext_cal_events_interview_id", columnList = "interview_id"),
                @Index(name = "idx_ext_cal_events_event_id", columnList = "event_id"),
                @Index(name = "idx_ext_cal_events_sync_status", columnList = "sync_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExternalCalendarEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private CalendarEvent event;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interview_id")
    private Interview interview;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "calendar_connection_id", nullable = false)
    private CalendarConnection calendarConnection;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 30)
    private CalendarProvider provider;

    @Column(name = "external_calendar_id", length = 255)
    private String externalCalendarId;

    @Column(name = "external_event_id", length = 255)
    private String externalEventId;

    @Column(name = "etag", length = 255)
    private String etag;

    @Column(name = "sync_direction", length = 30)
    @Builder.Default
    private String syncDirection = "OUTBOUND";

    @Enumerated(EnumType.STRING)
    @Column(name = "sync_status", nullable = false, length = 30)
    @Builder.Default
    private CalendarSyncStatus syncStatus = CalendarSyncStatus.PENDING;

    @Column(name = "last_synced_at")
    private LocalDateTime lastSyncedAt;

    @Column(name = "last_sync_attempt_at")
    private LocalDateTime lastSyncAttemptAt;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "external_series_id", length = 100)
    private String externalSeriesId;

    @Column(name = "external_occurrence_id", length = 100)
    private String externalOccurrenceId;

    @Column(name = "last_external_modified_at")
    private LocalDateTime lastExternalModifiedAt;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private int retryCount = 0;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.syncStatus == null) {
            this.syncStatus = CalendarSyncStatus.PENDING;
        }
        if (this.syncDirection == null) {
            this.syncDirection = "OUTBOUND";
        }
        if (this.version == null) {
            this.version = 0L;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
