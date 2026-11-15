package com.hyrrapp.common.supplychain.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupplyChainAuditDto {
    private String eventId;
    private String componentPurl;
    private String action;
    private String actorUsername;
    private String actorRole;
    private String ipAddress;
    private String outcome;
    private String details;
    private String payloadSha256;
    private Instant createdAt;
}

