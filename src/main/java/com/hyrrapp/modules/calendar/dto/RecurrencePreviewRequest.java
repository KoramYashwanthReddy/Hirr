package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.HolidayPolicy;
import com.hyrrapp.modules.calendar.entity.MonthlyPatternType;
import com.hyrrapp.modules.calendar.entity.RecurrencePattern;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecurrencePreviewRequest {

    @NotNull(message = "Start time is required")
    private LocalDateTime startTime;

    @NotNull(message = "End time is required")
    private LocalDateTime endTime;

    private String timezone;

    @NotNull(message = "Recurrence pattern is required")
    private RecurrencePattern recurrencePattern;

    @Builder.Default
    private Integer recurrenceInterval = 1;

    private LocalDateTime recurrenceEndDate;
    private Integer recurrenceCount;
    private String recurrenceDaysOfWeek;

    @Builder.Default
    private MonthlyPatternType monthlyPatternType = MonthlyPatternType.DAY_OF_MONTH;

    private Integer monthlyOrdinal;
    private String monthlyDayOfWeek;

    @Builder.Default
    private HolidayPolicy holidayPolicy = HolidayPolicy.SKIP_OCCURRENCE;
}
