package com.hyrrapp.modules.support.identityresolution.service;

import com.hyrrapp.modules.support.identityresolution.dto.*;

import java.util.List;

public interface CrossChannelIdentityResolutionService {

    List<ChannelIdentityDto> getIdentitiesForCustomer(Long customerId);

    ChannelIdentityDto linkIdentity(Long customerId, LinkChannelIdentityRequest request, Long actorUserId, String actorRole);

    ChannelIdentityDto verifyIdentity(String identityId, VerifyChannelIdentityRequest request, Long actorUserId);

    ChannelIdentityDto revokeIdentity(String identityId, String reason, Long actorUserId, String actorRole);

    CustomerContinuitySummaryDto getContinuitySummary(Long customerId);

    List<UnifiedConversationTimelineItemDto> getContinuityTimeline(Long customerId);

    List<IdentityConflictDto> getPendingConflicts();

    IdentityConflictDto resolveConflict(String conflictId, ResolveConflictRequest request, Long actorUserId, String actorRole);

    void associateInteractionToTicket(AssociateInteractionRequest request, Long actorUserId, String actorRole);

    CustomerIdentityLookupDto lookupCustomerByChannelIdentifier(ChannelType channelType, String identifier);
}

