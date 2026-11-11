package com.hyrrapp.modules.referral.linking.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LinkageHistoryDto {
    private Long id;
    private Long linkageId;
    private String actionType;
    private String previousState;
    private String newState;
    private String changeReason;
    private Long actorUserId;
    private String actorRole;
    private LocalDateTime createdAt;
}

