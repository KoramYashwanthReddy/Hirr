package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserAvailabilityExceptionDto {
    private Long id;
    private Long userId;
    private String userEmail;
    private String userName;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate exceptionDate;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime endTime;

    private Boolean isAvailable;
    private Boolean isAllDay;
    private String reason;
}
