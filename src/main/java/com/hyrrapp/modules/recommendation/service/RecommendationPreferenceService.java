package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;

/**
 * Service contract governing user recommendation preference customization and persistence.
 */
public interface RecommendationPreferenceService {

    /**
     * Resolves the recommendation preferences for the authenticated caller.
     * Returns default preferences if no custom preferences have been saved yet.
     */
    RecommendationPreferencesDto getPreferences(UserPrincipal principal);

    /**
     * Internal resolution by user ID.
     */
    RecommendationPreferencesDto getPreferences(Long userId);

    /**
     * Updates or creates custom recommendation preferences for the authenticated caller (full replacement).
     */
    RecommendationPreferencesDto updatePreferences(UserPrincipal principal, RecommendationPreferencesDto dto);

    /**
     * Partially updates recommendation preferences for the authenticated caller, preserving omitted fields.
     */
    RecommendationPreferencesDto patchPreferences(UserPrincipal principal, RecommendationPreferencesDto dto);

    /**
     * Resets the user's preferences to system enterprise defaults.
     */
    void resetPreferences(UserPrincipal principal);

    /**
     * Retrieves the supported recommendation category identifiers.
     */
    java.util.List<String> getSupportedCategories();

    /**
     * Retrieves the baseline documented default preferences.
     */
    RecommendationPreferencesDto getDefaultPreferences();
}
