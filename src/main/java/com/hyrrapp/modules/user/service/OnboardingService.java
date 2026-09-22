package com.hyrrapp.modules.user.service;

import com.hyrrapp.modules.user.dto.onboarding.*;
import com.hyrrapp.modules.user.entity.Skill;

import java.util.List;

public interface OnboardingService {

    OnboardingStatusResponse getOnboardingStatus(Long userId);

    OnboardingStatusResponse saveAboutYou(Long userId, SaveAboutYouRequest request);

    OnboardingStatusResponse saveExperience(Long userId, SaveExperienceRequest request);

    OnboardingStatusResponse saveSkills(Long userId, SaveSkillsRequest request);

    OnboardingStatusResponse saveJobPreferences(Long userId, SaveJobPreferencesRequest request);

    OnboardingStatusResponse saveCareerGoals(Long userId, SaveCareerGoalsRequest request);

    OnboardingStatusResponse completeOnboarding(Long userId);

    List<Skill> searchSkills(String query);
}
