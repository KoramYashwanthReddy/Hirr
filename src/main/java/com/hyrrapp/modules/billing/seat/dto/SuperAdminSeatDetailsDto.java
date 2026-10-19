package com.hyrrapp.modules.billing.seat.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuperAdminSeatDetailsDto {
    private CompanySeatInventoryDto inventory;
    private List<CompanySeatAllocationDto> activeAllocations;
    private List<CompanySeatAllocationHistoryDto> recentHistory;
    private int pendingInvitationsCount;
}
