package com.hyrrapp.modules.support.security.operations.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignProgressSummaryDto {

    private String campaignId;
    private String name;
    private String status;
    private Integer totalItems;
    private Integer reviewedItems;
    private Integer approvedItems;
    private Integer revokedItems;
    private Integer pendingItems;
    private Double completionPercentage;
}

