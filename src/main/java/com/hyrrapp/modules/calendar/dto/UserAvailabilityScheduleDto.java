package com.hyrrapp.modules.calendar.dto;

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
public class UserAvailabilityScheduleDto {
    private Long userId;
    private String userEmail;
    private String userName;
    private String timezone;
    private WorkingHoursDto workingHours;

    @Builder.Default
    private List<UserAvailabilityExceptionDto> exceptions = new ArrayList<>();

    @Builder.Default
    private List<AvailabilityIntervalDto> busyIntervals = new ArrayList<>();

    @Builder.Default
    private List<AvailabilityIntervalDto> availableSlots = new ArrayList<>();
}
