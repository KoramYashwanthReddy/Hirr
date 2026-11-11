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
public class RetryEventResponseDto {
    private Long failureId;
    private String eventId;
    private String status;
    private String message;
    private Integer attemptCount;
    private LocalDateTime retriedAt;
}

