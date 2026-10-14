package com.hyrrapp.modules.follow.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.BlockRequest;
import com.hyrrapp.modules.follow.dto.BlockedProfileResponse;
import com.hyrrapp.modules.follow.dto.ProfileReportRequest;
import com.hyrrapp.modules.superadmin.dto.ModerationReportResponse;
import org.springframework.data.domain.Pageable;

public interface RelationshipIntegrityService {

    /**
     * Blocks an eligible target profile. Automatically terminates any existing follow relationships
     * in both directions to uphold boundary integrity and privacy.
     */
    BlockedProfileResponse block(UserPrincipal blocker, BlockRequest request);

    /**
     * Unblocks an eligible target profile.
     */
    void unblock(UserPrincipal blocker, Long targetId, ProfileType targetType);

    /**
     * Checks if a directional or bidirectional block exists between two entities.
     */
    boolean isBlocked(ProfileType actorType, Long actorId, ProfileType targetType, Long targetId);

    /**
     * Retrieves paginated list of profiles blocked by the authenticated user.
     */
    PageResponse<BlockedProfileResponse> getBlockedProfiles(UserPrincipal blocker, Pageable pageable);

    /**
     * Submits a moderation report against an eligible profile without exposing reporter details.
     */
    ModerationReportResponse reportProfile(UserPrincipal reporter, ProfileReportRequest request, String ipAddress, String userAgent);
}
