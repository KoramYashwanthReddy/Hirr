package com.hyrrapp.modules.support.identityresolution.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IdentityConflictDto {
    private String conflictId;
    private ChannelType channelType;
    private String channelIdentifier;
    private Long existingCustomerId;
    private String existingCustomerEmail;
    private Long claimedCustomerId;
    private String claimedCustomerEmail;
    private String conflictReason;
    private IdentityConflictStatus status;
    private String resolutionNotes;
    private Long resolvedByUserId;
    private Instant resolvedAt;
    private Instant createdAt;
}

