package com.hyrrapp.modules.calendar.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SelectCalendarRequest {

    @NotBlank(message = "calendarId is required")
    private String calendarId;

    private String calendarName;
}
