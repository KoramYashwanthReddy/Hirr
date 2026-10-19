package com.hyrrapp.modules.calendar.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "calendar_sync_history",
        indexes = {
                @Index(name = "idx_cal_sync_hist_conn", columnList = "connection_id"),
                @Index(name = "idx_cal_sync_hist_user", columnList = "user_id"),
                @Index(name = "idx_cal_sync_hist_started", columnList = "started_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalendarSyncHistory {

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

    @Column(name = "direction", nullable = false, length = 30)
    private String direction;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "events_synced", nullable = false)
    @Builder.Default
    private int eventsSynced = 0;

    @Column(name = "events_failed", nullable = false)
    @Builder.Default
    private int eventsFailed = 0;

    @Column(name = "error_message", length = 2000)
    private String errorMessage;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        if (this.startedAt == null) {
            this.startedAt = LocalDateTime.now();
        }
    }
}
