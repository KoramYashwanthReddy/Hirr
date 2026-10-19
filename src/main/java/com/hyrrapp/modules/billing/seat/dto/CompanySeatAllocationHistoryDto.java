package com.hyrrapp.modules.billing.seat.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanySeatAllocationHistoryDto {
    private Long id;
    private Long companyId;
    private Long allocationId;
    private Long companyMemberId;
    private Long userId;
    private String action;
    private String actorEmail;
    private String previousStatus;
    private String newStatus;
    private String reason;
    private String details;
    private LocalDateTime createdAt;
}
