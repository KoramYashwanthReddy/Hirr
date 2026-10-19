package com.hyrrapp.modules.billing.seat.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuperAdminSeatDirectoryItemDto {
    private Long companyId;
    private String companyName;
    private String companySlug;
    private Long billingAccountId;
    private String planName;
    private int totalSeats;
    private int allocatedSeats;
    private int reservedSeats;
    private int availableSeats;
    private double utilizationPercentage;
    private boolean isOverAllocated;
    private boolean reserveInvitationSeats;
    private Integer customSeatLimit;
}
