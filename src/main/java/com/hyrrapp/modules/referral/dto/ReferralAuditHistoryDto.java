package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralAuditHistoryDto {
    private Long id;
    private Long findingId;
    private String action;
    private String actorUsername;
    private String details;
    private LocalDateTime createdAt;
}

