package com.hyrrapp.modules.referral.event.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ManualDispatchResponseDto {
    private int scannedCount;
    private int dispatchedCount;
    private int failedCount;
    private long executionTimeMs;
    private LocalDateTime executedAt;
    private String status;
}

