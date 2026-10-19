package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarAnalyticsFilter {

    @Builder.Default
    private String timeRange = "LAST_30_DAYS"; // TODAY, YESTERDAY, LAST_7_DAYS, LAST_30_DAYS, THIS_MONTH, PREVIOUS_MONTH, THIS_QUARTER, CUSTOM

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime endDate;

    private Long companyId;
    private Long interviewerId;
    private String status; // InterviewStatus or CalendarEventStatus
    private String round;
    private String meetingMode;
    private String jobTitle;

    @Builder.Default
    private String groupBy = "DAY"; // DAY, WEEK, MONTH

    @Builder.Default
    private String timezone = "UTC";

    @Builder.Default
    private int page = 0;

    @Builder.Default
    private int size = 20;

    @Builder.Default
    private String sortBy = "scheduledAt";

    public void setPreset(String preset) {
        this.timeRange = preset;
    }

    @Builder.Default
    private String sortDirection = "DESC";
}
