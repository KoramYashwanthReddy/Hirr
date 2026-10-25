package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.UserInterestProfileDto;
import com.hyrrapp.recommendation.enums.BehavioralIntent;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;

import java.util.Map;

public interface UserInterestProfilingService {

    UserInterestProfileDto getEffectiveProfile(RecommendationPrincipal principal);

    Map<String, Object> getBehavioralIntent(RecommendationPrincipal principal);

    UserInterestProfileDto rebuildProfile(RecommendationPrincipal principal);
}
