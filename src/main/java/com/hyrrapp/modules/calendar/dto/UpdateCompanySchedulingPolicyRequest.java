package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.hyrrapp.modules.calendar.entity.HolidayPolicy;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class UpdateCompanySchedulingPolicyRequest {

    @Size(max = 100, message = "Working days must not exceed 100 characters")
    private String workingDays;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime dailyStartTime;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime dailyEndTime;

    private HolidayPolicy defaultHolidayPolicy;

    @Min(value = 0, message = "Minimum notice hours cannot be negative")
    @Max(value = 168, message = "Minimum notice hours cannot exceed 168 (1 week)")
    private Integer minNoticeHours;

    @Min(value = 1, message = "Maximum scheduling horizon must be at least 1 day")
    @Max(value = 365, message = "Maximum scheduling horizon cannot exceed 365 days")
    private Integer maxSchedulingHorizonDays;

    @Min(value = 0, message = "Buffer minutes cannot be negative")
    @Max(value = 120, message = "Buffer minutes cannot exceed 120")
    private Integer bufferBetweenInterviewsMinutes;

    private Boolean allowHolidayScheduling;
}
