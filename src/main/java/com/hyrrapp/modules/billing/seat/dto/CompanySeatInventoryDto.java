package com.hyrrapp.modules.billing.seat.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanySeatInventoryDto {
    private Long companyId;
    private String companyName;
    private Long billingAccountId;
    private Long subscriptionId;
    private String planName;
    private String planTier;
    private int totalSeats;
    private int allocatedSeats;
    private int reservedSeats;
    private int availableSeats;
    private int suspendedSeats;
    private boolean isUnlimited;
    private boolean isOverAllocated;
    private int overAllocatedCount;
    private boolean reserveInvitationSeats;
    private Integer customSeatLimit;
    private double utilizationPercentage;
    private String allocationPolicy;
}
