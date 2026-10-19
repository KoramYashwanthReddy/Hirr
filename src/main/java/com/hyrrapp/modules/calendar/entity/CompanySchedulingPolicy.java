package com.hyrrapp.modules.calendar.entity;

import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(
        name = "company_scheduling_policies",
        indexes = {
                @Index(name = "idx_company_sched_policy_comp", columnList = "company_id", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanySchedulingPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false, unique = true)
    private Company company;

    @Column(name = "working_days", nullable = false, length = 100)
    @Builder.Default
    private String workingDays = "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY";

    @Column(name = "daily_start_time", nullable = false)
    @Builder.Default
    private LocalTime dailyStartTime = LocalTime.of(9, 0);

    @Column(name = "daily_end_time", nullable = false)
    @Builder.Default
    private LocalTime dailyEndTime = LocalTime.of(17, 0);

    @Enumerated(EnumType.STRING)
    @Column(name = "default_holiday_policy", nullable = false, length = 30)
    @Builder.Default
    private HolidayPolicy defaultHolidayPolicy = HolidayPolicy.SKIP_OCCURRENCE;

    @Column(name = "min_notice_hours", nullable = false)
    @Builder.Default
    private Integer minNoticeHours = 2;

    @Column(name = "max_scheduling_horizon_days", nullable = false)
    @Builder.Default
    private Integer maxSchedulingHorizonDays = 90;

    @Column(name = "buffer_between_interviews_minutes", nullable = false)
    @Builder.Default
    private Integer bufferBetweenInterviewsMinutes = 15;

    @Column(name = "allow_holiday_scheduling", nullable = false)
    @Builder.Default
    private boolean allowHolidayScheduling = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.workingDays == null || this.workingDays.isBlank()) {
            this.workingDays = "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY";
        }
        if (this.dailyStartTime == null) {
            this.dailyStartTime = LocalTime.of(9, 0);
        }
        if (this.dailyEndTime == null) {
            this.dailyEndTime = LocalTime.of(17, 0);
        }
        if (this.defaultHolidayPolicy == null) {
            this.defaultHolidayPolicy = HolidayPolicy.SKIP_OCCURRENCE;
        }
        if (this.minNoticeHours == null) {
            this.minNoticeHours = 2;
        }
        if (this.maxSchedulingHorizonDays == null) {
            this.maxSchedulingHorizonDays = 90;
        }
        if (this.bufferBetweenInterviewsMinutes == null) {
            this.bufferBetweenInterviewsMinutes = 15;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
