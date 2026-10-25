package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.hyrrapp.modules.calendar.entity.AvailabilitySource;
import com.hyrrapp.modules.calendar.entity.AvailabilityStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAvailabilitySlotRequest {

    @NotNull(message = "Start time is required")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime startTime;

    @NotNull(message = "End time is required")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime endTime;

    @Builder.Default
    private AvailabilitySource source = AvailabilitySource.MANUAL_OVERRIDE;

    @Builder.Default
    private AvailabilityStatus status = AvailabilityStatus.AVAILABLE;

    private String timezone;
    private Boolean isRecurring;
    private String recurrenceRule;
    private String notes;
}
