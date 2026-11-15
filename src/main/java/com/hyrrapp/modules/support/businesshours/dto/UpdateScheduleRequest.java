package com.hyrrapp.modules.support.businesshours.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateScheduleRequest {

    private String name;
    private String description;
    private String timezone;
    private Boolean isDefault;
    private String holidayCalendarId;
    private List<OperatingPeriodDto> operatingPeriods;
}

