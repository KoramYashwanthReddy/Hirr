package com.hyrrapp.modules.support.omnichannel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelHandoffDto {
    private String handoffId;
    private String conversationId;
    private String ticketReference;
    private String companyId;
    private String sourceChannel;
    private String targetChannel;
    private String targetEndpoint;
    private Long initiatedByUserId;
    private String initiatedByEmail;
    private Long assignedAgentId;
    private String assignedAgentEmail;
    private String handoffReason;
    private boolean identityVerified;
    private boolean consentVerified;
    private Instant createdAt;
}

