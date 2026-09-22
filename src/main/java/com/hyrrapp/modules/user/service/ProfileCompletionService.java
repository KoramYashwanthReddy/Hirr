package com.hyrrapp.modules.user.service;

import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;

public interface ProfileCompletionService {

    ProfileCompletionResponse calculateProfileCompletion(Long userId);

    int getCompletionPercentage(Long userId);
}
