package com.hyrrapp.social.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.dto.BlockRequest;
import com.hyrrapp.social.dto.BlockedProfileResponse;
import com.hyrrapp.social.dto.ModerationReportResponse;
import com.hyrrapp.social.dto.ProfileReportRequest;
import com.hyrrapp.social.security.UserPrincipal;
import org.springframework.data.domain.Pageable;

public interface RelationshipIntegrityService {

    BlockedProfileResponse block(UserPrincipal blocker, BlockRequest request);

    void unblock(UserPrincipal blocker, Long targetId, ProfileType targetType);

    boolean isBlocked(ProfileType actorType, Long actorId, ProfileType targetType, Long targetId);

    PageResponse<BlockedProfileResponse> getBlockedProfiles(UserPrincipal blocker, Pageable pageable);

    ModerationReportResponse reportProfile(UserPrincipal reporter, ProfileReportRequest request, String ipAddress, String userAgent);
}
