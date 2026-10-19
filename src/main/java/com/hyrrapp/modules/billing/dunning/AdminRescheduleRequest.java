package com.hyrrapp.modules.billing.dunning;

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
public class AdminRescheduleRequest {

    @NotNull(message = "New retry time is required")
    private LocalDateTime newRetryAt;

    private String reason;
}
