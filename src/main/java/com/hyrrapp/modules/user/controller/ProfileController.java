package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.dto.profile.ProfileRequests;
import com.hyrrapp.modules.user.service.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/profile", "/api/users/me/profile"})
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping
    public ResponseEntity<ApiResponse<FullProfileResponse>> getFullProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        FullProfileResponse response = profileService.getFullProfile(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Profile retrieved successfully", response));
    }

    @GetMapping({"/view/{userId}", "/{userId}"})
    public ResponseEntity<ApiResponse<FullProfileResponse>> getProfileByUserId(
            @PathVariable Long userId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        FullProfileResponse response = profileService.getFullProfileByUserId(userId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("User profile retrieved successfully", response));
    }

    @PutMapping("/header-intro")
    public ResponseEntity<ApiResponse<FullProfileResponse>> updateHeaderIntro(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.HeaderIntroRequest request) {
        FullProfileResponse response = profileService.updateHeaderIntro(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Header intro updated successfully", response));
    }

    @PutMapping("/about")
    public ResponseEntity<ApiResponse<FullProfileResponse>> updateAbout(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.AboutRequest request) {
        FullProfileResponse response = profileService.updateAbout(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("About summary updated successfully", response));
    }

    @PutMapping("/contact-info")
    public ResponseEntity<ApiResponse<FullProfileResponse>> updateContactInfo(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.ContactInfoRequest request) {
        FullProfileResponse response = profileService.updateContactInfo(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Contact info updated successfully", response));
    }

    @PutMapping("/preferences")
    public ResponseEntity<ApiResponse<FullProfileResponse>> updatePreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.PreferencesRequest request) {
        FullProfileResponse response = profileService.updatePreferences(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Preferences updated successfully", response));
    }

    @PutMapping("/custom-url")
    public ResponseEntity<ApiResponse<FullProfileResponse>> updateCustomUrl(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.CustomUrlRequest request) {
        FullProfileResponse response = profileService.updateCustomUrl(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Custom URL updated successfully", response));
    }

    @PutMapping("/causes")
    public ResponseEntity<ApiResponse<FullProfileResponse>> updateCauses(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody ProfileRequests.CausesRequest request) {
        FullProfileResponse response = profileService.updateCauses(userPrincipal.getUsername(), request.getCauses());
        return ResponseEntity.ok(ApiResponse.success("Causes updated successfully", response));
    }

    @RequestMapping(value = {"/photo", "/photo/upload"}, method = {RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<ApiResponse<FullProfileResponse>> updateProfilePhoto(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody ProfileRequests.PhotoRequest request) {
        FullProfileResponse response = profileService.updateProfilePhoto(userPrincipal.getUsername(), request.getPhotoUrl());
        return ResponseEntity.ok(ApiResponse.success("Profile photo updated successfully", response));
    }

    @DeleteMapping("/photo")
    public ResponseEntity<ApiResponse<FullProfileResponse>> deleteProfilePhoto(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        FullProfileResponse response = profileService.updateProfilePhoto(userPrincipal.getUsername(), null);
        return ResponseEntity.ok(ApiResponse.success("Profile photo deleted successfully", response));
    }

    @RequestMapping(value = {"/cover-photo", "/cover-photo/upload"}, method = {RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<ApiResponse<FullProfileResponse>> updateCoverPhoto(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody ProfileRequests.CoverPhotoRequest request) {
        FullProfileResponse response = profileService.updateCoverPhoto(userPrincipal.getUsername(), request.getCoverPhotoUrl());
        return ResponseEntity.ok(ApiResponse.success("Cover photo updated successfully", response));
    }

    @DeleteMapping("/cover-photo")
    public ResponseEntity<ApiResponse<FullProfileResponse>> deleteCoverPhoto(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        FullProfileResponse response = profileService.updateCoverPhoto(userPrincipal.getUsername(), null);
        return ResponseEntity.ok(ApiResponse.success("Cover photo deleted successfully", response));
    }

    // --- EXPERIENCE ENDPOINTS ---
    @PostMapping("/experiences")
    public ResponseEntity<ApiResponse<FullProfileResponse.ExperienceDTO>> saveExperience(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.ExperienceDTO dto) {
        FullProfileResponse.ExperienceDTO result = profileService.saveExperience(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Experience saved successfully", result));
    }

    @DeleteMapping("/experiences/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteExperience(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteExperience(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Experience deleted successfully", null));
    }

    // --- EDUCATION ENDPOINTS ---
    @PostMapping("/educations")
    public ResponseEntity<ApiResponse<FullProfileResponse.EducationDTO>> saveEducation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.EducationDTO dto) {
        FullProfileResponse.EducationDTO result = profileService.saveEducation(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Education saved successfully", result));
    }

    @DeleteMapping("/educations/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteEducation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteEducation(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Education deleted successfully", null));
    }

    // --- CERTIFICATION ENDPOINTS ---
    @PostMapping("/certifications")
    public ResponseEntity<ApiResponse<FullProfileResponse.CertificationDTO>> saveCertification(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.CertificationDTO dto) {
        FullProfileResponse.CertificationDTO result = profileService.saveCertification(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Certification saved successfully", result));
    }

    @DeleteMapping("/certifications/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCertification(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteCertification(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Certification deleted successfully", null));
    }

    // --- PROJECT ENDPOINTS ---
    @PostMapping("/projects")
    public ResponseEntity<ApiResponse<FullProfileResponse.ProjectDTO>> saveProject(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.ProjectDTO dto) {
        FullProfileResponse.ProjectDTO result = profileService.saveProject(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Project saved successfully", result));
    }

    @DeleteMapping("/projects/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteProject(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteProject(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Project deleted successfully", null));
    }

    // --- SKILL ENDPOINTS ---
    @PostMapping("/skills")
    public ResponseEntity<ApiResponse<FullProfileResponse.SkillDTO>> saveSkill(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.SkillDTO dto) {
        FullProfileResponse.SkillDTO result = profileService.saveSkill(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Skill saved successfully", result));
    }

    @DeleteMapping("/skills/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteSkill(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteSkill(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Skill deleted successfully", null));
    }

    // --- VOLUNTEER ENDPOINTS ---
    @PostMapping("/volunteers")
    public ResponseEntity<ApiResponse<FullProfileResponse.VolunteerDTO>> saveVolunteer(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.VolunteerDTO dto) {
        FullProfileResponse.VolunteerDTO result = profileService.saveVolunteer(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Volunteer experience saved successfully", result));
    }

    @DeleteMapping("/volunteers/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteVolunteer(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteVolunteer(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Volunteer experience deleted successfully", null));
    }

    // --- HONOR ENDPOINTS ---
    @PostMapping("/honors")
    public ResponseEntity<ApiResponse<FullProfileResponse.HonorDTO>> saveHonor(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.HonorDTO dto) {
        FullProfileResponse.HonorDTO result = profileService.saveHonor(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Honor saved successfully", result));
    }

    @DeleteMapping("/honors/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteHonor(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteHonor(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Honor deleted successfully", null));
    }

    // --- PUBLICATION ENDPOINTS ---
    @PostMapping("/publications")
    public ResponseEntity<ApiResponse<FullProfileResponse.PublicationDTO>> savePublication(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.PublicationDTO dto) {
        FullProfileResponse.PublicationDTO result = profileService.savePublication(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Publication saved successfully", result));
    }

    @DeleteMapping("/publications/{id}")
    public ResponseEntity<ApiResponse<Void>> deletePublication(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deletePublication(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Publication deleted successfully", null));
    }

    // --- PATENT ENDPOINTS ---
    @PostMapping("/patents")
    public ResponseEntity<ApiResponse<FullProfileResponse.PatentDTO>> savePatent(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.PatentDTO dto) {
        FullProfileResponse.PatentDTO result = profileService.savePatent(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Patent saved successfully", result));
    }

    @DeleteMapping("/patents/{id}")
    public ResponseEntity<ApiResponse<Void>> deletePatent(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deletePatent(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Patent deleted successfully", null));
    }

    // --- TEST SCORE ENDPOINTS ---
    @PostMapping("/test-scores")
    public ResponseEntity<ApiResponse<FullProfileResponse.TestScoreDTO>> saveTestScore(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.TestScoreDTO dto) {
        FullProfileResponse.TestScoreDTO result = profileService.saveTestScore(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Test score saved successfully", result));
    }

    @DeleteMapping("/test-scores/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteTestScore(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteTestScore(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Test score deleted successfully", null));
    }

    // --- COURSE ENDPOINTS ---
    @PostMapping("/courses")
    public ResponseEntity<ApiResponse<FullProfileResponse.CourseDTO>> saveCourse(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.CourseDTO dto) {
        FullProfileResponse.CourseDTO result = profileService.saveCourse(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Course saved successfully", result));
    }

    @DeleteMapping("/courses/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCourse(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteCourse(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Course deleted successfully", null));
    }

    // --- ORGANIZATION ENDPOINTS ---
    @PostMapping("/organizations")
    public ResponseEntity<ApiResponse<FullProfileResponse.OrganizationDTO>> saveOrganization(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.OrganizationDTO dto) {
        FullProfileResponse.OrganizationDTO result = profileService.saveOrganization(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Organization saved successfully", result));
    }

    @DeleteMapping("/organizations/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteOrganization(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteOrganization(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Organization deleted successfully", null));
    }

    // --- CAREER BREAK ENDPOINTS ---
    @PostMapping("/career-breaks")
    public ResponseEntity<ApiResponse<FullProfileResponse.CareerBreakDTO>> saveCareerBreak(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FullProfileResponse.CareerBreakDTO dto) {
        FullProfileResponse.CareerBreakDTO result = profileService.saveCareerBreak(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Career break saved successfully", result));
    }

    @DeleteMapping("/career-breaks/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCareerBreak(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteCareerBreak(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Career break deleted successfully", null));
    }
}
