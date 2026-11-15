package com.hyrrapp.modules.support.identityresolution.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerContinuitySummaryDto {
    private Long customerId;
    private String customerEmail;
    private String customerName;
    private String companyId;
    private List<ChannelIdentityDto> identities;
    private List<UnifiedConversationTimelineItemDto> timeline;
    private int activeTicketsCount;
    private int activeChatSessionsCount;
    private int verifiedChannelsCount;
    private boolean hasActiveConflicts;
}

