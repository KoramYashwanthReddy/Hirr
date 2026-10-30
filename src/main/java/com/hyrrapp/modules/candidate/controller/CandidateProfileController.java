package com.hyrrapp.modules.candidate.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.*;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/candidates")
@RequiredArgsConstructor
public class CandidateProfileController {

    private final CandidateProfileService profileService;

    // --- Core Profile Endpoints ---

    @GetMapping("/me/profile")
    public ResponseEntity<ApiResponse<CandidateProfileDto>> getMyProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        CandidateProfileDto result = profileService.getMyProfile(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Candidate profile retrieved successfully", result));
    }

    @PostMapping("/me/profile/initialize")
    public ResponseEntity<ApiResponse<CandidateProfileDto>> initializeMyProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        CandidateProfileDto result = profileService.initializeMyProfile(userPrincipal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Candidate profile initialized successfully", result));
    }

    @PutMapping("/me/profile")
    public ResponseEntity<ApiResponse<CandidateProfileDto>> updateMyProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CandidateProfileUpdateRequest request) {
        CandidateProfileDto result = profileService.updateMyProfile(userPrincipal, request);
        return ResponseEntity.ok(ApiResponse.success("Candidate profile updated successfully", result));
    }

    @GetMapping("/{candidateId}/profile")
    public ResponseEntity<ApiResponse<CandidateProfileDto>> getCandidateProfile(
            @PathVariable Long candidateId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        CandidateProfileDto result = profileService.getCandidateProfile(candidateId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Candidate profile retrieved successfully", result));
    }

    @GetMapping("/me/completeness")
    public ResponseEntity<ApiResponse<ProfileCompletionResponse>> getMyCompleteness(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        ProfileCompletionResponse result = profileService.getMyCompleteness(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Profile completeness calculated successfully", result));
    }

    @PutMapping("/me/visibility")
    public ResponseEntity<ApiResponse<CandidateProfileDto>> updateMyVisibility(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CandidateProfileVisibilityRequest request) {
        CandidateProfileDto result = profileService.updateMyVisibility(userPrincipal, request);
        return ResponseEntity.ok(ApiResponse.success("Profile visibility updated successfully", result));
    }

    @GetMapping("/me/privacy")
    public ResponseEntity<ApiResponse<CandidatePrivacySettingsDto>> getMyPrivacySettings(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        CandidatePrivacySettingsDto result = profileService.getMyPrivacySettings(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Candidate privacy settings retrieved successfully", result));
    }

    @PutMapping("/me/privacy")
    public ResponseEntity<ApiResponse<CandidatePrivacySettingsDto>> updateMyPrivacySettings(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CandidatePrivacySettingsDto dto) {
        CandidatePrivacySettingsDto result = profileService.updateMyPrivacySettings(userPrincipal, dto);
        return ResponseEntity.ok(ApiResponse.success("Candidate privacy settings updated successfully", result));
    }

    // --- Candidate Recruitment Records (Applications) ---

    @GetMapping("/me/applications")
    public ResponseEntity<ApiResponse<List<CandidateApplicationSummaryDto>>> getMyApplications(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<CandidateApplicationSummaryDto> list = profileService.getMyApplications(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Candidate applications retrieved successfully", list));
    }

    @GetMapping("/me/applications/{applicationId}")
    public ResponseEntity<ApiResponse<CandidateApplicationSummaryDto>> getMyApplicationById(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long applicationId) {
        CandidateApplicationSummaryDto result = profileService.getMyApplicationById(userPrincipal, applicationId);
        return ResponseEntity.ok(ApiResponse.success("Candidate application details retrieved successfully", result));
    }

    // --- Skills Endpoints ---

    @GetMapping("/me/skills")
    public ResponseEntity<ApiResponse<List<CandidateSkillDto>>> getMySkills(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<CandidateSkillDto> list = profileService.getMySkills(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Candidate skills retrieved successfully", list));
    }

    @PostMapping("/me/skills")
    public ResponseEntity<ApiResponse<CandidateSkillDto>> addSkill(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CandidateSkillDto dto) {
        CandidateSkillDto result = profileService.addSkill(userPrincipal, dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Skill added successfully", result));
    }

    @PutMapping("/me/skills/{id}")
    public ResponseEntity<ApiResponse<CandidateSkillDto>> updateSkill(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody CandidateSkillDto dto) {
        CandidateSkillDto result = profileService.updateSkill(userPrincipal, id, dto);
        return ResponseEntity.ok(ApiResponse.success("Skill updated successfully", result));
    }

    @DeleteMapping("/me/skills/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteSkill(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteSkill(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Skill deleted successfully", null));
    }

    // --- Employment History Endpoints ---

    @GetMapping("/me/employment")
    public ResponseEntity<ApiResponse<List<CandidateEmploymentDto>>> getMyEmployment(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<CandidateEmploymentDto> list = profileService.getMyEmploymentHistory(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Employment history retrieved successfully", list));
    }

    @PostMapping("/me/employment")
    public ResponseEntity<ApiResponse<CandidateEmploymentDto>> addEmployment(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CandidateEmploymentDto dto) {
        CandidateEmploymentDto result = profileService.addEmployment(userPrincipal, dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Employment record added successfully", result));
    }

    @PutMapping("/me/employment/{id}")
    public ResponseEntity<ApiResponse<CandidateEmploymentDto>> updateEmployment(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody CandidateEmploymentDto dto) {
        CandidateEmploymentDto result = profileService.updateEmployment(userPrincipal, id, dto);
        return ResponseEntity.ok(ApiResponse.success("Employment record updated successfully", result));
    }

    @DeleteMapping("/me/employment/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteEmployment(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteEmployment(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Employment record deleted successfully", null));
    }

    // --- Education History Endpoints ---

    @GetMapping("/me/education")
    public ResponseEntity<ApiResponse<List<CandidateEducationDto>>> getMyEducation(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<CandidateEducationDto> list = profileService.getMyEducationHistory(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Education history retrieved successfully", list));
    }

    @PostMapping("/me/education")
    public ResponseEntity<ApiResponse<CandidateEducationDto>> addEducation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CandidateEducationDto dto) {
        CandidateEducationDto result = profileService.addEducation(userPrincipal, dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Education record added successfully", result));
    }

    @PutMapping("/me/education/{id}")
    public ResponseEntity<ApiResponse<CandidateEducationDto>> updateEducation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody CandidateEducationDto dto) {
        CandidateEducationDto result = profileService.updateEducation(userPrincipal, id, dto);
        return ResponseEntity.ok(ApiResponse.success("Education record updated successfully", result));
    }

    @DeleteMapping("/me/education/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteEducation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteEducation(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Education record deleted successfully", null));
    }

    // --- Certifications Endpoints ---

    @GetMapping("/me/certifications")
    public ResponseEntity<ApiResponse<List<CandidateCertificationDto>>> getMyCertifications(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<CandidateCertificationDto> list = profileService.getMyCertifications(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Certifications retrieved successfully", list));
    }

    @PostMapping("/me/certifications")
    public ResponseEntity<ApiResponse<CandidateCertificationDto>> addCertification(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CandidateCertificationDto dto) {
        CandidateCertificationDto result = profileService.addCertification(userPrincipal, dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Certification added successfully", result));
    }

    @PutMapping("/me/certifications/{id}")
    public ResponseEntity<ApiResponse<CandidateCertificationDto>> updateCertification(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody CandidateCertificationDto dto) {
        CandidateCertificationDto result = profileService.updateCertification(userPrincipal, id, dto);
        return ResponseEntity.ok(ApiResponse.success("Certification updated successfully", result));
    }

    @DeleteMapping("/me/certifications/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCertification(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteCertification(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Certification deleted successfully", null));
    }

    // --- Projects Endpoints ---

    @GetMapping("/me/projects")
    public ResponseEntity<ApiResponse<List<CandidateProjectDto>>> getMyProjects(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<CandidateProjectDto> list = profileService.getMyProjects(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Projects retrieved successfully", list));
    }

    @PostMapping("/me/projects")
    public ResponseEntity<ApiResponse<CandidateProjectDto>> addProject(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CandidateProjectDto dto) {
        CandidateProjectDto result = profileService.addProject(userPrincipal, dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Project added successfully", result));
    }

    @PutMapping("/me/projects/{id}")
    public ResponseEntity<ApiResponse<CandidateProjectDto>> updateProject(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody CandidateProjectDto dto) {
        CandidateProjectDto result = profileService.updateProject(userPrincipal, id, dto);
        return ResponseEntity.ok(ApiResponse.success("Project updated successfully", result));
    }

    @DeleteMapping("/me/projects/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteProject(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteProject(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Project deleted successfully", null));
    }
}
