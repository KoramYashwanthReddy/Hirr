package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.calendar.dto.UserAvailabilityExceptionDto;
import com.hyrrapp.modules.calendar.dto.WorkingHoursDto;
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
public class InterviewerAvailabilityDto {

    private Long interviewerId;
    private String name;
    private String email;
    private String timezone;
    private WorkingHoursDto workingHours;

    @Builder.Default
    private List<UserAvailabilityExceptionDto> exceptions = new ArrayList<>();
}

