package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ShareInteractionOutcome;
import com.hyrrapp.modules.referral.model.SharingChannel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShareInteractionSummaryDto {
    private Long tokenId;
    private long totalInteractions;
    private Map<SharingChannel, Long> channelCounts;
    private Map<ShareInteractionOutcome, Long> outcomeCounts;
    private LocalDateTime lastInteractedAt;
}

