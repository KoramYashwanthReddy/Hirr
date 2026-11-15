package com.hyrrapp.modules.support.security.operations.dto;

import lombok.*;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccessReviewCampaignDto {

    private Long id;
    private String campaignId;
    private String name;
    private String description;
    private String scopeType;
    private Long companyId;
    private String status;
    private String campaignOwner;
    private OffsetDateTime startDate;
    private OffsetDateTime dueDate;
    private Integer totalItems;
    private Integer reviewedItems;
    private Integer approvedItems;
    private Integer revokedItems;
    private Integer remediationPendingItems;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}

