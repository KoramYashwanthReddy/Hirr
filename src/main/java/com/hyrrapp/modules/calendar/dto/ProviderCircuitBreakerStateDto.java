package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProviderCircuitBreakerStateDto {

    private CalendarProvider provider;

    private String state; // HEALTHY, DEGRADED, CIRCUIT_OPEN

    private int consecutiveFailures;

    private long totalRequests;

    private long totalFailures;

    private double failureRatePercentage;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime lastFailureTime;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime lastSuccessTime;

    private String lastErrorMessage;

    private boolean executionAllowed;
}
