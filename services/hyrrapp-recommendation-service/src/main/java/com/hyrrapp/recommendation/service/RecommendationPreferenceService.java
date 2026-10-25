package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.UserRecommendationPreferenceDto;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;

import java.util.List;
import java.util.Map;

public interface RecommendationPreferenceService {

    UserRecommendationPreferenceDto getPreferences(RecommendationPrincipal principal);

    UserRecommendationPreferenceDto updatePreferences(RecommendationPrincipal principal, UserRecommendationPreferenceDto dto);

    UserRecommendationPreferenceDto patchPreferences(RecommendationPrincipal principal, UserRecommendationPreferenceDto dto);

    void resetPreferences(RecommendationPrincipal principal);

    List<String> getSupportedCategories();

    Map<String, Object> getDefaultPreferences();
}
