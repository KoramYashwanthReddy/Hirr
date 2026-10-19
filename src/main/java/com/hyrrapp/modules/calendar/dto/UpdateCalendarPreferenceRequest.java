package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.hyrrapp.modules.calendar.entity.CalendarViewType;
import com.hyrrapp.modules.calendar.entity.LandingDateBehavior;
import com.hyrrapp.modules.preference.entity.WeekStartDay;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCalendarPreferenceRequest {

    private CalendarViewType defaultView;

    private WeekStartDay weekStartDay;

    @Size(max = 64, message = "Timezone identifier cannot exceed 64 characters")
    private String timezone;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime workingHoursStart;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime workingHoursEnd;

    private Boolean showWeekends;

    private Boolean compactDensity;

    private LandingDateBehavior defaultLandingDate;

    private Boolean highlightConflicts;

    private Boolean showDeclinedEvents;
}
