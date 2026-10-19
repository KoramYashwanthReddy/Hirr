package com.hyrrapp.modules.calendar.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.preference.entity.WeekStartDay;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * HIRRAPP CALENDAR — MODULE 19
 * User-level calendar view, layout, and interaction preferences.
 */
@Entity
@Table(
        name = "calendar_user_preferences",
        indexes = {
                @Index(name = "idx_cal_user_pref_user_id", columnList = "user_id", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalendarUserPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_view", nullable = false, length = 30)
    @Builder.Default
    private CalendarViewType defaultView = CalendarViewType.MONTH;

    @Enumerated(EnumType.STRING)
    @Column(name = "week_start_day", nullable = false, length = 20)
    @Builder.Default
    private WeekStartDay weekStartDay = WeekStartDay.MONDAY;

    @Column(name = "timezone", nullable = false, length = 64)
    @Builder.Default
    private String timezone = "UTC";

    @Column(name = "working_hours_start", nullable = false)
    @Builder.Default
    private LocalTime workingHoursStart = LocalTime.of(9, 0);

    @Column(name = "working_hours_end", nullable = false)
    @Builder.Default
    private LocalTime workingHoursEnd = LocalTime.of(17, 0);

    @Column(name = "show_weekends", nullable = false)
    @Builder.Default
    private boolean showWeekends = true;

    @Column(name = "compact_density", nullable = false)
    @Builder.Default
    private boolean compactDensity = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_landing_date", nullable = false, length = 30)
    @Builder.Default
    private LandingDateBehavior defaultLandingDate = LandingDateBehavior.TODAY;

    @Column(name = "highlight_conflicts", nullable = false)
    @Builder.Default
    private boolean highlightConflicts = true;

    @Column(name = "show_declined_events", nullable = false)
    @Builder.Default
    private boolean showDeclinedEvents = false;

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
