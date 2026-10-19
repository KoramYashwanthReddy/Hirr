package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.calendar.entity.CalendarViewType;
import com.hyrrapp.modules.calendar.entity.LandingDateBehavior;
import com.hyrrapp.modules.preference.entity.WeekStartDay;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CalendarUserPreferenceDto {

    private Long id;
    private Long userId;
    private String userEmail;

    private CalendarViewType defaultView;
    private WeekStartDay weekStartDay;
    private String timezone;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime workingHoursStart;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime workingHoursEnd;

    private boolean showWeekends;
    private boolean compactDensity;
    private LandingDateBehavior defaultLandingDate;
    private boolean highlightConflicts;
    private boolean showDeclinedEvents;

    private LocalDateTime updatedAt;
}
