package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.DeliveryAttemptStatus;
import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfferDeliveryAttemptDto {

    private Long id;
    private Long offerId;
    private Long companyId;
    private Long candidateId;
    private String deliveryChannel;
    private String recipientEmail;
    private String idempotencyKey;
    private DeliveryAttemptStatus status;
    private String providerMessageId;
    private Boolean isResend;
    private LocalDateTime attemptTimestamp;
    private LocalDateTime deliveredTimestamp;
    private String errorMessage;
    private Long initiatedByUserId;
}

