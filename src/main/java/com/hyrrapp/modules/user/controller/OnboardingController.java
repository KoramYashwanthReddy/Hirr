package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.onboarding.*;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.service.OnboardingService;
import com.hyrrapp.modules.user.service.ProfileCompletionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class OnboardingController {

    private final OnboardingService onboardingService;
    private final ProfileCompletionService profileCompletionService;

    @GetMapping("/api/users/me/onboarding")
    public ResponseEntity<ApiResponse<OnboardingStatusResponse>> getOnboardingStatus(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        OnboardingStatusResponse response = onboardingService.getOnboardingStatus(userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success("Onboarding status retrieved successfully", response));
    }

    @PutMapping("/api/users/me/onboarding/about")
    public ResponseEntity<ApiResponse<OnboardingStatusResponse>> saveAboutYou(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody SaveAboutYouRequest request) {
        OnboardingStatusResponse response = onboardingService.saveAboutYou(userPrincipal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success("About you information saved successfully", response));
    }

    @PutMapping("/api/users/me/onboarding/experience")
    public ResponseEntity<ApiResponse<OnboardingStatusResponse>> saveExperience(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody SaveExperienceRequest request) {
        OnboardingStatusResponse response = onboardingService.saveExperience(userPrincipal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success("Experience details saved successfully", response));
    }

    @PutMapping("/api/users/me/onboarding/skills")
    public ResponseEntity<ApiResponse<OnboardingStatusResponse>> saveSkills(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody SaveSkillsRequest request) {
        OnboardingStatusResponse response = onboardingService.saveSkills(userPrincipal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success("Primary skills saved successfully", response));
    }

    @PutMapping("/api/users/me/onboarding/job-preferences")
    public ResponseEntity<ApiResponse<OnboardingStatusResponse>> saveJobPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody SaveJobPreferencesRequest request) {
        OnboardingStatusResponse response = onboardingService.saveJobPreferences(userPrincipal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success("Job preferences saved successfully", response));
    }

    @PutMapping("/api/users/me/onboarding/career-goals")
    public ResponseEntity<ApiResponse<OnboardingStatusResponse>> saveCareerGoals(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody SaveCareerGoalsRequest request) {
        OnboardingStatusResponse response = onboardingService.saveCareerGoals(userPrincipal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success("Career goals saved successfully", response));
    }

    @PostMapping("/api/users/me/onboarding/complete")
    public ResponseEntity<ApiResponse<OnboardingStatusResponse>> completeOnboarding(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        OnboardingStatusResponse response = onboardingService.completeOnboarding(userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success("Onboarding completed successfully", response));
    }

    @GetMapping("/api/users/me/profile-completion")
    public ResponseEntity<ApiResponse<ProfileCompletionResponse>> getProfileCompletion(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        ProfileCompletionResponse response = profileCompletionService.calculateProfileCompletion(userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success("Profile completion calculated successfully", response));
    }

    @GetMapping("/api/skills/search")
    public ResponseEntity<ApiResponse<List<Skill>>> searchSkills(
            @RequestParam(value = "q", required = false) String query) {
        List<Skill> skills = onboardingService.searchSkills(query);
        return ResponseEntity.ok(ApiResponse.success("Skills retrieved successfully", skills));
    }
}
