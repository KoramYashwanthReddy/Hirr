package com.hyrrapp.modules.preference.service;

import com.hyrrapp.modules.preference.dto.UserPreferenceRequest;
import com.hyrrapp.modules.preference.dto.UserPreferenceResponse;
import com.hyrrapp.modules.preference.entity.UserPreference;

public interface UserPreferenceService {

    UserPreferenceResponse getPreferences(String userEmail);

    UserPreferenceResponse updatePreferences(String userEmail, UserPreferenceRequest request);

    UserPreferenceResponse patchPreferences(String userEmail, UserPreferenceRequest request);

    UserPreferenceResponse resetPreferences(String userEmail);

    UserPreference getOrCreateUserPreference(String userEmail);

    UserPreference getOrCreateUserPreference(Long userId);
}
