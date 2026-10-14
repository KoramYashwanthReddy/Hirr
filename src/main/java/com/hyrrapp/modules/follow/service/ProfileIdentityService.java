package com.hyrrapp.modules.follow.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileIdentity;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.entity.TargetType;

/**
 * Service responsible for resolving and validating profile identities and permissions
 * across personal user profiles and corporate company profiles.
 */
public interface ProfileIdentityService {

    /**
     * Resolves and authorizes the acting profile identity for an authenticated session.
     * When actingAsCompanyId is supplied, validates that the actor is authorized to act on behalf of that company.
     * When actingAsCompanyId is null, resolves to the actor's verified personal profile identity.
     */
    ProfileIdentity resolveActorIdentity(UserPrincipal principal, Long actingAsCompanyId);

    /**
     * Validates that the target profile exists, is eligible (active, not deleted), and returns its canonical ProfileIdentity.
     */
    ProfileIdentity validateTargetProfile(ProfileType targetType, Long targetId);

    /**
     * Validates that an actor profile is not attempting to follow itself.
     */
    void validateNotSelfFollow(ProfileIdentity actor, ProfileIdentity target);

    /**
     * Converts TargetType to ProfileType.
     */
    ProfileType toProfileType(TargetType targetType);

    /**
     * Converts ProfileType to TargetType.
     */
    TargetType toTargetType(ProfileType profileType);

    /**
     * Resolves an arbitrary profile identifier and explicit profile type into its canonical ProfileIdentity.
     * Guarantees identity safety and prevents numeric ID collision between users and companies.
     */
    ProfileIdentity resolveCanonicalIdentity(ProfileType profileType, Long profileId);

    /**
     * Verifies whether a given profile is eligible to participate in follow actions (active, non-deleted, etc.).
     */
    boolean isProfileEligible(ProfileType profileType, Long profileId);

    /**
     * Validates that an actor profile identity exists and is eligible to perform follow actions.
     */
    ProfileIdentity validateActorProfile(ProfileType actorType, Long actorId);

    /**
     * Validates viewer authorization to access a profile's relationship lists (followers/following)
     * enforcing existing platform privacy and visibility settings.
     */
    void validateProfileListAccess(UserPrincipal viewerPrincipal, ProfileType profileType, Long profileId);

    /**
     * Resolves the viewer-specific follow state and network metrics for a target profile.
     * Safe for both authenticated and anonymous viewers.
     */
    com.hyrrapp.modules.follow.dto.FollowStatusResponse resolveViewerStatus(UserPrincipal viewerPrincipal, ProfileType targetType, Long targetId);
}
