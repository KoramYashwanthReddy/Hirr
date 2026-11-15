package com.hyrrapp.modules.support.businesshours.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateScheduleRequest {

    private String name;
    private String description;
    private String timezone;
    private String scope;
    private String tenantId;
    private boolean isDefault;
    private String holidayCalendarId;

    @Builder.Default
    private List<OperatingPeriodDto> operatingPeriods = new ArrayList<>();
}

