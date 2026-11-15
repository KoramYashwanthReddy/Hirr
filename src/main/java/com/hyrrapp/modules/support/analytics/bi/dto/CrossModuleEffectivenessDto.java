package com.hyrrapp.modules.support.analytics.bi.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrossModuleEffectivenessDto {

    // Module 137: Self-Service Portal, Knowledge Base & Guided Troubleshooting
    private long totalTroubleshootingSessions;
    private long confirmedSelfServiceResolutions;
    private long escalatedToTicketCount;
    private Double selfServiceResolutionRatePercent;
    private Double selfServiceEscalationRatePercent;
    private long overdueArticleReviewCount;
    private String module137DataStatus;

    // Module 138: Omnichannel Support Communication & Conversation Continuity
    private long totalOmnichannelMessages;
    private long inboundMessages;
    private long outboundMessages;
    private Map<String, Long> channelVolumeBreakdown;
    private long deliveredOutboundCount;
    private long failedOutboundCount;
    private long reconciliationRequiredCount;
    private Double outboundDeliverySuccessRatePercent;
    private long crossChannelHandoffCount;
    private Double verifiedHandoffContinuityRatePercent;
    private String module138DataStatus;

    // Module 139: Support Automation Rules, Event-Driven Workflows & Intelligent Escalation
    private long totalLiveAutomationExecutions;
    private long completedAutomationExecutions;
    private long partialFailureExecutions;
    private long failedAutomationExecutions;
    private long deduplicatedEventCount;
    private long retriedExecutionCount;
    private long ruleTriggeredEscalationCount;
    private Double automationSuccessRatePercent;
    private String module139DataStatus;
}

