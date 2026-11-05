package com.hyrrapp.search.personalization.service;

import com.hyrrapp.search.personalization.dto.*;
import com.hyrrapp.search.personalization.model.PreferenceCategory;
import com.hyrrapp.search.security.SearchPrincipal;

/**
 * Service interface for managing user-specific search personalization preferences (Module 71).
 */
public interface SearchPreferencesService {

    /**
     * Retrieves preferences for the authenticated user, or returns default settings if none exist.
     */
    SearchPreferencesDto getPreferences(SearchPrincipal principal);

    /**
     * Creates or updates complete preferences for the authenticated user.
     */
    SearchPreferencesDto savePreferences(SearchPreferencesDto preferences, SearchPrincipal principal);

    /**
     * Partially updates a specific preference category.
     */
    SearchPreferencesDto updateCategory(PreferenceCategory category, UpdatePreferenceCategoryRequest request, SearchPrincipal principal);

    /**
     * Resets preferences to factory defaults for the authenticated user.
     */
    SearchPreferencesDto resetPreferences(SearchPrincipal principal);

    /**
     * Toggles the master personalizationEnabled switch.
     */
    SearchPreferencesDto togglePersonalization(boolean enabled, SearchPrincipal principal);

    /**
     * Previews how the user's active preferences apply to a sample query and item.
     */
    PersonalizationPreviewDto previewPersonalization(String query, Long sampleJobId, SearchPrincipal principal);

    /**
     * Resolves effective preferences taking explicit query parameters into account.
     */
    EffectivePreferencesDto getEffectivePreferences(
            String explicitLocation,
            String explicitWorkMode,
            String explicitEmploymentType,
            String explicitSkills,
            SearchPrincipal principal
    );
}

