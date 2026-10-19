package com.hyrrapp.modules.billing.dto.publishing;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SchedulePublicationRequest {
    @NotNull(message = "scheduledPublishAt is required")
    @Future(message = "scheduledPublishAt must be in the future")
    private Instant scheduledPublishAt;

    private String notes;
}
