package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelationshipOwnershipHistoryDto {
    private String historyId;
    private String relationshipId;
    private Long previousOwnerId;
    private String previousOwnerName;
    private Long newOwnerId;
    private String newOwnerName;
    private Long reassignedById;
    private String reassignedByName;
    private String reassignmentReason;
    private LocalDateTime reassignedAt;
}

