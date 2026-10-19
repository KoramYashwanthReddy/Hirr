package com.hyrrapp.modules.billing.organization.dto;

import com.hyrrapp.modules.billing.organization.BillingOwnershipTransferStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OwnershipTransferResponseDto {
    private Long id;
    private Long companyId;
    private Long billingAccountId;
    private String transferToken;
    private Long currentOwnerUserId;
    private String currentOwnerEmail;
    private Long targetOwnerUserId;
    private String targetOwnerEmail;
    private String reason;
    private BillingOwnershipTransferStatus status;
    private LocalDateTime expiresAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
}
