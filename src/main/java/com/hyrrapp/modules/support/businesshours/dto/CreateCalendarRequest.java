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
public class CreateCalendarRequest {

    private String name;
    private String description;
    private String timezone;
    private String tenantId;

    @Builder.Default
    private List<HolidayEntryDto> holidays = new ArrayList<>();
}

