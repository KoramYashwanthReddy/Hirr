package com.hyrrapp.modules.billing.quota.dto;

import com.hyrrapp.modules.billing.quota.QuotaReservationStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuotaReservationDto {

    private Long id;
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private String metricKey;
    private String reservationKey;
    private BigDecimal reservedQuantity;
    private QuotaReservationStatus status;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime committedAt;
    private LocalDateTime releasedAt;
    private String releaseReason;
}
