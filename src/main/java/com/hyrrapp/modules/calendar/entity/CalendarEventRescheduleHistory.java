package com.hyrrapp.modules.calendar.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.interview.entity.Interview;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "calendar_event_reschedule_history",
        indexes = {
                @Index(name = "idx_cerh_event_id", columnList = "event_id"),
                @Index(name = "idx_cerh_interview_id", columnList = "interview_id"),
                @Index(name = "idx_cerh_created_at", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalendarEventRescheduleHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private CalendarEvent event;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interview_id")
    private Interview interview;

    @Column(name = "previous_start_time", nullable = false)
    private LocalDateTime previousStartTime;

    @Column(name = "previous_end_time", nullable = false)
    private LocalDateTime previousEndTime;

    @Column(name = "new_start_time", nullable = false)
    private LocalDateTime newStartTime;

    @Column(name = "new_end_time", nullable = false)
    private LocalDateTime newEndTime;

    @Column(name = "previous_timezone", length = 50)
    private String previousTimezone;

    @Column(name = "new_timezone", length = 50)
    private String newTimezone;

    @Column(name = "reason", length = 500)
    private String reason;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rescheduled_by_user_id", nullable = false)
    private User rescheduledBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
