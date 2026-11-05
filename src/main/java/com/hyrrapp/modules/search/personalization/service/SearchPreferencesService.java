package com.hyrrapp.modules.search.personalization.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.personalization.dto.SearchPreferencesDtos.*;

public interface SearchPreferencesService {
    SearchPreferencesDto getPreferences(UserPrincipal principal);
    SearchPreferencesDto savePreferences(SearchPreferencesDto preferences, UserPrincipal principal);
    SearchPreferencesDto updateCategory(String category, UpdatePreferenceCategoryRequest request, UserPrincipal principal);
    SearchPreferencesDto resetPreferences(UserPrincipal principal);
    SearchPreferencesDto togglePersonalization(boolean enabled, UserPrincipal principal);
    PersonalizationPreviewDto previewPersonalization(String query, Long sampleJobId, UserPrincipal principal);
    EffectivePreferencesDto getEffectivePreferences(
            String location, String workMode, String employmentType, String skills, UserPrincipal principal
    );
}

