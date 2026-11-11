package com.hyrrapp.modules.referral.escrow.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EscrowAuditLogDto {

    private Long id;
    private Long allocationId;
    private Long payableId;
    private Long companyId;
    private String action;
    private String previousStatus;
    private String newStatus;
    private Long actorId;
    private String actorType;
    private String reason;
    private String idempotencyKey;
    private String correlationId;
    private LocalDateTime createdAt;
}

