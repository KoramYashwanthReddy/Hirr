package com.hyrrapp.modules.support.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryRetryResultDto {
    private String eventId;
    private String status;
    private String message;
    private String scheduledRetryAt;
    private String operator;
}

