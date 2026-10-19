package com.hyrrapp.modules.billing.seat.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EligibleMemberDto {
    private Long companyMemberId;
    private Long userId;
    private String name;
    private String email;
    private String role;
    private String membershipStatus;
    private boolean hasActiveAllocation;
    private Long activeAllocationId;
}
