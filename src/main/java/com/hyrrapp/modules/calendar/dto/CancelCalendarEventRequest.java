package com.hyrrapp.modules.calendar.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelCalendarEventRequest {

    @Size(max = 500, message = "Cancellation reason must not exceed 500 characters")
    private String reason;

    @Builder.Default
    private String scope = "THIS_EVENT"; // "THIS_EVENT" or "ALL_EVENTS"
}
