package com.hyrrapp.social.service;

import com.hyrrapp.social.domain.ProfileIdentity;
import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.dto.FollowStatusResponse;
import com.hyrrapp.social.entity.TargetType;
import com.hyrrapp.social.security.UserPrincipal;

/**
 * Service responsible for resolving and validating profile identities and permissions
 * across personal user profiles and corporate company profiles.
 */
public interface ProfileIdentityService {

    ProfileIdentity resolveActorIdentity(UserPrincipal principal, Long actingAsCompanyId);

    ProfileIdentity validateTargetProfile(ProfileType targetType, Long targetId);

    void validateNotSelfFollow(ProfileIdentity actor, ProfileIdentity target);

    ProfileType toProfileType(TargetType targetType);

    TargetType toTargetType(ProfileType profileType);

    ProfileIdentity resolveCanonicalIdentity(ProfileType profileType, Long profileId);

    boolean isProfileEligible(ProfileType profileType, Long profileId);

    ProfileIdentity validateActorProfile(ProfileType actorType, Long actorId);

    void validateProfileListAccess(UserPrincipal viewerPrincipal, ProfileType profileType, Long profileId);

    FollowStatusResponse resolveViewerStatus(UserPrincipal viewerPrincipal, ProfileType targetType, Long targetId);
}
