package com.hyrrapp.modules.billing.seat.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateSeatPolicyRequest {
    private Boolean reserveInvitationSeats;
    private Integer customSeatLimit;
    private Boolean allowOverAllocation;
}
