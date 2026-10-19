package com.hyrrapp.modules.billing.seat.dto;

import com.hyrrapp.modules.billing.seat.SeatAllocationStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanySeatAllocationDto {
    private Long id;
    private Long companyId;
    private Long companyMemberId;
    private Long userId;
    private String memberName;
    private String memberEmail;
    private String memberRole;
    private String seatType;
    private SeatAllocationStatus status;
    private LocalDateTime allocatedAt;
    private String allocatedByEmail;
    private LocalDateTime releasedAt;
    private String releaseReason;
    private String notes;
}
