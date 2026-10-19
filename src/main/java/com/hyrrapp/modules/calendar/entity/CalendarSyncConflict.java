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
        name = "calendar_sync_conflicts",
        indexes = {
                @Index(name = "idx_cal_conflict_user_status", columnList = "user_id, resolution_status"),
                @Index(name = "idx_cal_conflict_conn", columnList = "connection_id"),
                @Index(name = "idx_cal_conflict_event", columnList = "event_id"),
                @Index(name = "idx_cal_conflict_interview", columnList = "interview_id"),
                @Index(name = "idx_cal_conflict_created", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalendarSyncConflict {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "connection_id", nullable = false)
    private CalendarConnection calendarConnection;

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

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 30)
    private CalendarProvider provider;

    @Column(name = "external_calendar_id", length = 255)
    private String externalCalendarId;

    @Column(name = "external_event_id", length = 255)
    private String externalEventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "conflict_type", nullable = false, length = 50)
    private ConflictType conflictType;

    @Column(name = "conflict_reason", length = 500)
    private String conflictReason;

    @Column(name = "internal_data", columnDefinition = "TEXT")
    private String internalData;

    @Column(name = "external_data", columnDefinition = "TEXT")
    private String externalData;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_strategy", nullable = false, length = 50)
    @Builder.Default
    private ConflictResolutionStrategy resolutionStrategy = ConflictResolutionStrategy.UNRESOLVED;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_status", nullable = false, length = 30)
    @Builder.Default
    private ConflictResolutionStatus resolutionStatus = ConflictResolutionStatus.PENDING;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by_user_id")
    private User resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.resolutionStatus == null) {
            this.resolutionStatus = ConflictResolutionStatus.PENDING;
        }
        if (this.resolutionStrategy == null) {
            this.resolutionStrategy = ConflictResolutionStrategy.UNRESOLVED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
