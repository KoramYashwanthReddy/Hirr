package com.hyrrapp.notification.automation;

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
public class ScheduleWorkflowRequest {

    @NotNull(message = "ruleId is required")
    private Long ruleId;

    @NotNull(message = "scheduledTime is required")
    private LocalDateTime scheduledTime;

    @Builder.Default
    private String timeZone = "UTC";

    private String correlationId;
}

