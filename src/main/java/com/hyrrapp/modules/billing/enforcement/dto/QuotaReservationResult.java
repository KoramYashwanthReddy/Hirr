package com.hyrrapp.modules.billing.enforcement.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.billing.enforcement.entity.RecruitmentReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class QuotaReservationResult {

    private String reservationId;
    private Long companyId;
    private String featureKey;
    private RecruitmentReservationStatus status;
    private Long quantity;
    private Instant expiresAt;
    private Long remainingUnits;
    private Long effectiveUsage;
    private Long quotaLimit;
    private String idempotencyKey;
    private String message;
}

