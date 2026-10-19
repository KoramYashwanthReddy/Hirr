package com.hyrrapp.modules.calendar.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.interview.entity.Interview;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "calendar_events",
        indexes = {
                @Index(name = "idx_cal_events_calendar_id", columnList = "calendar_id"),
                @Index(name = "idx_cal_events_start_end", columnList = "start_time, end_time"),
                @Index(name = "idx_cal_events_calendar_dates", columnList = "calendar_id, start_time, end_time"),
                @Index(name = "idx_cal_events_interview_id", columnList = "interview_id"),
                @Index(name = "idx_cal_events_created_by", columnList = "created_by_user_id"),
                @Index(name = "idx_cal_events_status", columnList = "status"),
                @Index(name = "uk_cal_events_idempotency", columnList = "idempotency_key", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalendarEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "calendar_id", nullable = false)
    private Calendar calendar;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 40)
    private CalendarEventType eventType;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    @Column(name = "is_all_day", nullable = false)
    @Builder.Default
    private boolean isAllDay = false;

    @Column(name = "timezone", length = 50)
    @Builder.Default
    private String timezone = "UTC";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private CalendarEventStatus status = CalendarEventStatus.SCHEDULED;

    @Enumerated(EnumType.STRING)
    @Column(name = "recurrence_pattern", length = 30)
    @Builder.Default
    private RecurrencePattern recurrencePattern = RecurrencePattern.NONE;

    @Column(name = "recurrence_interval")
    @Builder.Default
    private Integer recurrenceInterval = 1;

    @Column(name = "recurrence_end_date")
    private LocalDateTime recurrenceEndDate;

    @Column(name = "recurrence_count")
    private Integer recurrenceCount;

    @Column(name = "recurrence_days_of_week", length = 100)
    private String recurrenceDaysOfWeek;

    @Enumerated(EnumType.STRING)
    @Column(name = "monthly_pattern_type", length = 30)
    @Builder.Default
    private MonthlyPatternType monthlyPatternType = MonthlyPatternType.DAY_OF_MONTH;

    @Column(name = "monthly_ordinal")
    private Integer monthlyOrdinal;

    @Column(name = "monthly_day_of_week", length = 20)
    private String monthlyDayOfWeek;

    @Enumerated(EnumType.STRING)
    @Column(name = "holiday_policy", length = 30)
    @Builder.Default
    private HolidayPolicy holidayPolicy = HolidayPolicy.SKIP_OCCURRENCE;

    @Column(name = "is_exception", nullable = false)
    @Builder.Default
    private boolean isException = false;

    @Column(name = "original_start_time")
    private LocalDateTime originalStartTime;

    @Column(name = "series_id", length = 100)
    private String seriesId;

    @Column(name = "parent_event_id")
    private Long parentEventId;

    @Column(name = "is_recurring", nullable = false)
    @Builder.Default
    private boolean isRecurring = false;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by_user_id")
    private User cancelledBy;

    @Column(name = "rescheduled_count", nullable = false)
    @Builder.Default
    private Integer rescheduledCount = 0;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdBy;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interview_id")
    private Interview interview;

    @Column(name = "location", length = 500)
    private String location;

    @Column(name = "meeting_link", length = 1000)
    private String meetingLink;

    @Enumerated(EnumType.STRING)
    @Column(name = "meeting_mode", length = 30)
    private MeetingMode meetingMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "meeting_provider", length = 50)
    private MeetingProvider meetingProvider;

    @Enumerated(EnumType.STRING)
    @Column(name = "meeting_status", length = 30)
    private MeetingStatus meetingStatus;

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

    @Column(name = "color", length = 30)
    private String color;

    @Column(name = "idempotency_key", length = 255)
    private String idempotencyKey;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<CalendarParticipant> participants = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = CalendarEventStatus.SCHEDULED;
        }
        if (this.timezone == null || this.timezone.isBlank()) {
            this.timezone = "UTC";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public String getMeetingUrl() {
        return getMeetingLink();
    }

    public void setMeetingUrl(String url) {
        setMeetingLink(url);
    }

    public Boolean getIsException() {
        return isException;
    }

    public void setIsException(Boolean isException) {
        this.isException = Boolean.TRUE.equals(isException);
    }

    public boolean isException() {
        return isException;
    }

    public void setException(boolean isException) {
        this.isException = isException;
    }
}
