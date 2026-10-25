package com.hyrrapp.profile.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.profile.dto.*;
import com.hyrrapp.profile.security.ProfilePrincipal;
import com.hyrrapp.profile.service.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/profile", "/api/v1/profile"})
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping
    public ResponseEntity<ApiResponse<FullProfileDto>> getMyProfile(
            @AuthenticationPrincipal ProfilePrincipal principal) {
        FullProfileDto dto = profileService.getFullProfile(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success("Profile retrieved successfully", dto));
    }

    @GetMapping("/completion")
    public ResponseEntity<ApiResponse<ProfileCompletionDto>> getProfileCompletion(
            @AuthenticationPrincipal ProfilePrincipal principal) {
        ProfileCompletionDto dto = profileService.calculateCompletion(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success("Profile completion calculated successfully", dto));
    }

    @GetMapping({"/view/{userId}", "/{userId}"})
    public ResponseEntity<ApiResponse<FullProfileDto>> getProfileByUserId(
            @PathVariable Long userId,
            @AuthenticationPrincipal ProfilePrincipal principal) {
        Long requestingUserId = principal != null ? principal.getUserId() : null;
        FullProfileDto dto = profileService.getPublicProfile(userId, requestingUserId);
        return ResponseEntity.ok(ApiResponse.success("Profile retrieved successfully", dto));
    }

    @PutMapping("/header-intro")
    public ResponseEntity<ApiResponse<FullProfileDto>> updateHeaderIntro(
            @AuthenticationPrincipal ProfilePrincipal principal,
            @Valid @RequestBody ProfileRequests.HeaderIntroRequest request) {
        FullProfileDto dto = profileService.updateHeaderIntro(principal.getUserId(), request);
        return ResponseEntity.ok(ApiResponse.success("Header intro updated successfully", dto));
    }

    @PutMapping("/about")
    public ResponseEntity<ApiResponse<FullProfileDto>> updateAbout(
            @AuthenticationPrincipal ProfilePrincipal principal,
            @Valid @RequestBody ProfileRequests.AboutRequest request) {
        FullProfileDto dto = profileService.updateAbout(principal.getUserId(), request);
        return ResponseEntity.ok(ApiResponse.success("About summary updated successfully", dto));
    }

    @PutMapping("/contact-info")
    public ResponseEntity<ApiResponse<FullProfileDto>> updateContactInfo(
            @AuthenticationPrincipal ProfilePrincipal principal,
            @Valid @RequestBody ProfileRequests.ContactInfoRequest request) {
        FullProfileDto dto = profileService.updateContactInfo(principal.getUserId(), request);
        return ResponseEntity.ok(ApiResponse.success("Contact info updated successfully", dto));
    }

    @PutMapping("/visibility")
    public ResponseEntity<ApiResponse<FullProfileDto>> updateVisibility(
            @AuthenticationPrincipal ProfilePrincipal principal,
            @Valid @RequestBody ProfileRequests.VisibilityRequest request) {
        FullProfileDto dto = profileService.updateVisibility(principal.getUserId(), request.getPublicVisibility());
        return ResponseEntity.ok(ApiResponse.success("Visibility updated successfully", dto));
    }

    // --- Experiences ---

    @GetMapping("/experiences")
    public ResponseEntity<ApiResponse<List<ExperienceDto>>> getExperiences(
            @AuthenticationPrincipal ProfilePrincipal principal) {
        List<ExperienceDto> list = profileService.getExperiences(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success("Experiences retrieved successfully", list));
    }

    @GetMapping("/experiences/{id}")
    public ResponseEntity<ApiResponse<ExperienceDto>> getExperienceById(
            @PathVariable Long id,
            @AuthenticationPrincipal ProfilePrincipal principal) {
        ExperienceDto dto = profileService.getExperienceById(principal.getUserId(), id);
        return ResponseEntity.ok(ApiResponse.success("Experience retrieved successfully", dto));
    }

    @PostMapping("/experiences")
    public ResponseEntity<ApiResponse<ExperienceDto>> createExperience(
            @AuthenticationPrincipal ProfilePrincipal principal,
            @Valid @RequestBody ExperienceDto request) {
        ExperienceDto dto = profileService.saveExperience(principal.getUserId(), request);
        return ResponseEntity.ok(ApiResponse.success("Experience saved successfully", dto));
    }

    @PutMapping("/experiences/{id}")
    public ResponseEntity<ApiResponse<ExperienceDto>> updateExperience(
            @PathVariable Long id,
            @AuthenticationPrincipal ProfilePrincipal principal,
            @Valid @RequestBody ExperienceDto request) {
        request.setId(id);
        ExperienceDto dto = profileService.saveExperience(principal.getUserId(), request);
        return ResponseEntity.ok(ApiResponse.success("Experience updated successfully", dto));
    }

    @DeleteMapping("/experiences/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteExperience(
            @PathVariable Long id,
            @AuthenticationPrincipal ProfilePrincipal principal) {
        profileService.deleteExperience(principal.getUserId(), id);
        return ResponseEntity.ok(ApiResponse.success("Experience deleted successfully", null));
    }

    // --- Educations ---

    @GetMapping("/educations")
    public ResponseEntity<ApiResponse<List<EducationDto>>> getEducations(
            @AuthenticationPrincipal ProfilePrincipal principal) {
        List<EducationDto> list = profileService.getEducations(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success("Educations retrieved successfully", list));
    }

    @GetMapping("/educations/{id}")
    public ResponseEntity<ApiResponse<EducationDto>> getEducationById(
            @PathVariable Long id,
            @AuthenticationPrincipal ProfilePrincipal principal) {
        EducationDto dto = profileService.getEducationById(principal.getUserId(), id);
        return ResponseEntity.ok(ApiResponse.success("Education retrieved successfully", dto));
    }

    @PostMapping("/educations")
    public ResponseEntity<ApiResponse<EducationDto>> createEducation(
            @AuthenticationPrincipal ProfilePrincipal principal,
            @Valid @RequestBody EducationDto request) {
        EducationDto dto = profileService.saveEducation(principal.getUserId(), request);
        return ResponseEntity.ok(ApiResponse.success("Education saved successfully", dto));
    }

    @PutMapping("/educations/{id}")
    public ResponseEntity<ApiResponse<EducationDto>> updateEducation(
            @PathVariable Long id,
            @AuthenticationPrincipal ProfilePrincipal principal,
            @Valid @RequestBody EducationDto request) {
        request.setId(id);
        EducationDto dto = profileService.saveEducation(principal.getUserId(), request);
        return ResponseEntity.ok(ApiResponse.success("Education updated successfully", dto));
    }

    @DeleteMapping("/educations/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteEducation(
            @PathVariable Long id,
            @AuthenticationPrincipal ProfilePrincipal principal) {
        profileService.deleteEducation(principal.getUserId(), id);
        return ResponseEntity.ok(ApiResponse.success("Education deleted successfully", null));
    }

    // --- Skills ---

    @GetMapping("/skills")
    public ResponseEntity<ApiResponse<List<SkillDto>>> getSkills(
            @AuthenticationPrincipal ProfilePrincipal principal) {
        List<SkillDto> list = profileService.getSkills(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success("Skills retrieved successfully", list));
    }

    @PostMapping("/skills")
    public ResponseEntity<ApiResponse<SkillDto>> saveSkill(
            @AuthenticationPrincipal ProfilePrincipal principal,
            @Valid @RequestBody SkillDto request) {
        SkillDto dto = profileService.saveSkill(principal.getUserId(), request);
        return ResponseEntity.ok(ApiResponse.success("Skill saved successfully", dto));
    }

    @DeleteMapping("/skills/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteSkill(
            @PathVariable Long id,
            @AuthenticationPrincipal ProfilePrincipal principal) {
        profileService.deleteSkill(principal.getUserId(), id);
        return ResponseEntity.ok(ApiResponse.success("Skill deleted successfully", null));
    }

    // --- Preferences ---

    @GetMapping("/preferences")
    public ResponseEntity<ApiResponse<JobPreferenceDto>> getPreferences(
            @AuthenticationPrincipal ProfilePrincipal principal) {
        JobPreferenceDto dto = profileService.getJobPreferences(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success("Preferences retrieved successfully", dto));
    }

    @PutMapping("/preferences")
    public ResponseEntity<ApiResponse<JobPreferenceDto>> updatePreferences(
            @AuthenticationPrincipal ProfilePrincipal principal,
            @RequestBody ProfileRequests.PreferencesRequest request) {
        JobPreferenceDto dto = profileService.updatePreferences(principal.getUserId(), request);
        return ResponseEntity.ok(ApiResponse.success("Preferences updated successfully", dto));
    }
}
