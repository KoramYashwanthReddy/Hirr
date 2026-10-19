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
public class WorkingHoursDto {
    private Long userId;
    private String userEmail;
    private String userName;
    private String timezone;
    @Builder.Default
    private Integer defaultBufferBeforeMinutes = 0;
    @Builder.Default
    private Integer defaultBufferAfterMinutes = 0;
    @Builder.Default
    private List<WorkingHoursPeriodDto> periods = new ArrayList<>();
}
