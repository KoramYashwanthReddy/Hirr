package com.hyrrapp.modules.support.omnichannel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelConversationViewDto {
    private String conversationId;
    private String ticketReference;
    private String ticketStatus;
    private String ticketSubject;
    private String companyId;
    private Long customerUserId;
    private String customerEmail;
    private String customerName;
    private String activeChannel;
    private List<String> participatingChannels;
    private Long assignedAgentId;
    private String assignedAgentEmail;
    private List<OmnichannelMessageDto> messages;
    private List<OmnichannelHandoffDto> handoffHistory;
    private List<OmnichannelChannelCapabilityDto> availableChannels;
    private Instant lastActivityAt;
}

