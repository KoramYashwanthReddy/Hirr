package com.hyrrapp.modules.support.omnichannel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelOperationalMetricsDto {
    private long totalOperationalChannels;
    private long totalUnconfiguredChannels;
    private long inboundMessagesProcessed;
    private long outboundMessagesSubmitted;
    private long deliveredMessagesCount;
    private long failedMessagesCount;
    private long retryPendingMessagesCount;
    private long reconciliationRequiredCount;
    private long duplicateWebhooksRejected;
    private long quarantinedUnverifiedInboundCount;
    private long totalChannelHandoffs;
    private Map<String, Long> messagesByChannel;
}

