package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.response.BehavioralIntentSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.ProfileRebuildResponseDto;
import com.hyrrapp.modules.recommendation.dto.response.UserInterestProfileDto;

/**
 * Service contract for calculating, retrieving, caching, and rebuilding
 * user interest profiles and behavioral intent classifications.
 */
public interface UserInterestProfilingService {

    /**
     * Retrieves the current effective user interest profile, checking Redis cache first,
     * then PostgreSQL persistence, and dynamically recomputing if missing or stale.
     */
    UserInterestProfileDto getEffectiveProfile(UserPrincipal principal);

    /**
     * Retrieves the current effective user interest profile by user ID for internal service consumers.
     */
    UserInterestProfileDto getEffectiveProfile(Long userId);

    /**
     * Deterministically calculates, persists, and caches a fresh user interest profile.
     */
    UserInterestProfileDto calculateAndSaveProfile(Long userId);

    /**
     * Retrieves a summarized behavioral intent view with primary/secondary classifications and triggering signals.
     */
    BehavioralIntentSummaryDto getBehavioralIntent(UserPrincipal principal);

    /**
     * Explicitly forces an authorized recomputation of the user's interest profile.
     */
    ProfileRebuildResponseDto rebuildProfile(UserPrincipal principal);

    /**
     * Clears cached interest profile in Redis and Spring cache.
     */
    void invalidateProfileCache(Long userId);
}
