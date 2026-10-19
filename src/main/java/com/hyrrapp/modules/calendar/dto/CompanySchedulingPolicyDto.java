package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.hyrrapp.modules.calendar.entity.HolidayPolicy;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanySchedulingPolicyDto {

    private Long id;
    private Long companyId;
    private String workingDays;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime dailyStartTime;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime dailyEndTime;

    private HolidayPolicy defaultHolidayPolicy;
    private Integer minNoticeHours;
    private Integer maxSchedulingHorizonDays;
    private Integer bufferBetweenInterviewsMinutes;
    private boolean allowHolidayScheduling;
}
