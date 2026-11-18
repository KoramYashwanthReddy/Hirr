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
@RequestMapping({"/api/profile", "/api/users/me/profile", "/api/v1/profile"})
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.user.service.ProfileCompletionService profileCompletionService;

    @GetMapping("/completion")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse>> getMyProfileCompletion(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (userPrincipal == null) {
            throw new com.hyrrapp.common.exception.UnauthorizedException("Authentication is required");
        }
        if (profileCompletionService == null) {
            return ResponseEntity.ok(ApiResponse.success("Profile completion service is currently unavailable", null));
        }
        com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse response =
                profileCompletionService.calculateProfileCompletion(userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success("Profile completion calculated successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<FullProfileResponse>> getFullProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        FullProfileResponse response = profileService.getFullProfile(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Profile retrieved successfully", response));
    }

    @GetMapping({"/view/{userId}", "/{userId}", "/user/{userId}"})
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

    @PutMapping({"/initial-setup", "/initial"})
    public ResponseEntity<ApiResponse<FullProfileResponse>> saveInitialProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.InitialProfileRequest request) {
        FullProfileResponse response = profileService.saveInitialProfile(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Initial profile saved successfully", response));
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

    @GetMapping("/preferences")
    public ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> getPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        FullProfileResponse.JobPreferenceDTO response = profileService.getJobPreferences(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Preferences retrieved successfully", response));
    }

    @PutMapping("/preferences")
    public ResponseEntity<ApiResponse<FullProfileResponse>> updatePreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.PreferencesRequest request) {
        FullProfileResponse response = profileService.updatePreferences(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Preferences updated successfully", response));
    }

    @GetMapping({"/preferences/career", "/career-preferences"})
    public ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> getCareerPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        FullProfileResponse.JobPreferenceDTO response = profileService.getJobPreferences(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Career preferences retrieved successfully", response));
    }

    @PutMapping({"/preferences/career", "/career-preferences"})
    public ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> updateCareerPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.CareerPreferencesRequest request) {
        FullProfileResponse.JobPreferenceDTO response = profileService.updateCareerPreferences(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Career preferences updated successfully", response));
    }

    @GetMapping({"/preferences/jobs", "/preferences/job-characteristics"})
    public ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> getJobCharacteristics(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        FullProfileResponse.JobPreferenceDTO response = profileService.getJobPreferences(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Job preferences retrieved successfully", response));
    }

    @PutMapping({"/preferences/jobs", "/preferences/job-characteristics"})
    public ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> updateJobCharacteristics(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.JobCharacteristicsRequest request) {
        FullProfileResponse.JobPreferenceDTO response = profileService.updateJobCharacteristics(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Job preferences updated successfully", response));
    }

    @GetMapping("/preferences/compensation")
    public ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> getCompensationPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        FullProfileResponse.JobPreferenceDTO response = profileService.getJobPreferences(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Compensation preferences retrieved successfully", response));
    }

    @PutMapping("/preferences/compensation")
    public ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> updateCompensationPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.CompensationPreferencesRequest request) {
        FullProfileResponse.JobPreferenceDTO response = profileService.updateCompensationPreferences(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Compensation preferences updated successfully", response));
    }

    @GetMapping("/preferences/availability")
    public ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> getAvailabilityPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        FullProfileResponse.JobPreferenceDTO response = profileService.getJobPreferences(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Availability preferences retrieved successfully", response));
    }

    @PutMapping("/preferences/availability")
    public ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> updateAvailabilityPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.AvailabilityPreferencesRequest request) {
        FullProfileResponse.JobPreferenceDTO response = profileService.updateAvailabilityPreferences(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Availability preferences updated successfully", response));
    }

    @GetMapping("/preferences/contact")
    public ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> getRecruiterContactPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        FullProfileResponse.JobPreferenceDTO response = profileService.getJobPreferences(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recruiter contact preferences retrieved successfully", response));
    }

    @PutMapping("/preferences/contact")
    public ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> updateRecruiterContactPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.RecruiterContactPreferencesRequest request) {
        FullProfileResponse.JobPreferenceDTO response = profileService.updateRecruiterContactPreferences(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Recruiter contact preferences updated successfully", response));
    }

    @GetMapping("/preferences/goals")
    public ResponseEntity<ApiResponse<List<String>>> getCareerGoals(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<String> response = profileService.getCareerGoals(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Career goals retrieved successfully", response));
    }

    @PutMapping("/preferences/goals")
    public ResponseEntity<ApiResponse<List<String>>> updateCareerGoals(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody List<String> goals) {
        List<String> response = profileService.updateCareerGoals(userPrincipal.getUsername(), goals);
        return ResponseEntity.ok(ApiResponse.success("Career goals updated successfully", response));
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
            @Valid @RequestBody ProfileRequests.CausesRequest request) {
        FullProfileResponse response = profileService.updateCauses(userPrincipal.getUsername(), request.getCauses());
        return ResponseEntity.ok(ApiResponse.success("Causes updated successfully", response));
    }

    @RequestMapping(value = {"/photo", "/photo/upload"}, method = {RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<ApiResponse<FullProfileResponse>> updateProfilePhoto(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ProfileRequests.PhotoRequest request) {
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
            @Valid @RequestBody ProfileRequests.CoverPhotoRequest request) {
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
    @GetMapping({"/experiences", "/experience"})
    public ResponseEntity<ApiResponse<List<FullProfileResponse.ExperienceDTO>>> getExperiences(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<FullProfileResponse.ExperienceDTO> list = profileService.getExperiences(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Experiences retrieved successfully", list));
    }

    @GetMapping({"/experiences/{id}", "/experience/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.ExperienceDTO>> getExperienceById(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        FullProfileResponse.ExperienceDTO result = profileService.getExperienceById(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Experience retrieved successfully", result));
    }

    @PostMapping({"/experiences", "/experience"})
    public ResponseEntity<ApiResponse<FullProfileResponse.ExperienceDTO>> saveExperience(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FullProfileResponse.ExperienceDTO dto) {
        FullProfileResponse.ExperienceDTO result = profileService.saveExperience(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Experience saved successfully", result));
    }

    @PutMapping({"/experiences/{id}", "/experience/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.ExperienceDTO>> updateExperience(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody FullProfileResponse.ExperienceDTO dto) {
        dto.setId(id);
        FullProfileResponse.ExperienceDTO result = profileService.saveExperience(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Experience updated successfully", result));
    }

    @DeleteMapping({"/experiences/{id}", "/experience/{id}"})
    public ResponseEntity<ApiResponse<Void>> deleteExperience(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteExperience(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Experience deleted successfully", null));
    }

    // --- EDUCATION ENDPOINTS ---
    @GetMapping({"/educations", "/education"})
    public ResponseEntity<ApiResponse<List<FullProfileResponse.EducationDTO>>> getEducations(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<FullProfileResponse.EducationDTO> list = profileService.getEducations(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Educations retrieved successfully", list));
    }

    @GetMapping({"/educations/{id}", "/education/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.EducationDTO>> getEducationById(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        FullProfileResponse.EducationDTO result = profileService.getEducationById(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Education retrieved successfully", result));
    }

    @PostMapping({"/educations", "/education"})
    public ResponseEntity<ApiResponse<FullProfileResponse.EducationDTO>> saveEducation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FullProfileResponse.EducationDTO dto) {
        FullProfileResponse.EducationDTO result = profileService.saveEducation(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Education saved successfully", result));
    }

    @PutMapping({"/educations/{id}", "/education/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.EducationDTO>> updateEducation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody FullProfileResponse.EducationDTO dto) {
        dto.setId(id);
        FullProfileResponse.EducationDTO result = profileService.saveEducation(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Education updated successfully", result));
    }

    @DeleteMapping({"/educations/{id}", "/education/{id}"})
    public ResponseEntity<ApiResponse<Void>> deleteEducation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteEducation(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Education deleted successfully", null));
    }

    // --- CERTIFICATION ENDPOINTS ---
    @GetMapping({"/certifications", "/certification"})
    public ResponseEntity<ApiResponse<List<FullProfileResponse.CertificationDTO>>> getCertifications(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<FullProfileResponse.CertificationDTO> list = profileService.getCertifications(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Certifications retrieved successfully", list));
    }

    @GetMapping({"/certifications/{id}", "/certification/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.CertificationDTO>> getCertificationById(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        FullProfileResponse.CertificationDTO result = profileService.getCertificationById(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Certification retrieved successfully", result));
    }

    @PostMapping({"/certifications", "/certification"})
    public ResponseEntity<ApiResponse<FullProfileResponse.CertificationDTO>> saveCertification(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FullProfileResponse.CertificationDTO dto) {
        FullProfileResponse.CertificationDTO result = profileService.saveCertification(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Certification saved successfully", result));
    }

    @PutMapping({"/certifications/{id}", "/certification/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.CertificationDTO>> updateCertification(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody FullProfileResponse.CertificationDTO dto) {
        dto.setId(id);
        FullProfileResponse.CertificationDTO result = profileService.saveCertification(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Certification updated successfully", result));
    }

    @DeleteMapping({"/certifications/{id}", "/certification/{id}"})
    public ResponseEntity<ApiResponse<Void>> deleteCertification(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteCertification(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Certification deleted successfully", null));
    }

    // --- PROJECT ENDPOINTS ---
    @GetMapping({"/projects", "/project"})
    public ResponseEntity<ApiResponse<List<FullProfileResponse.ProjectDTO>>> getProjects(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<FullProfileResponse.ProjectDTO> list = profileService.getProjects(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Projects retrieved successfully", list));
    }

    @GetMapping({"/projects/{id}", "/project/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.ProjectDTO>> getProjectById(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        FullProfileResponse.ProjectDTO result = profileService.getProjectById(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Project retrieved successfully", result));
    }

    @PostMapping({"/projects", "/project"})
    public ResponseEntity<ApiResponse<FullProfileResponse.ProjectDTO>> saveProject(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FullProfileResponse.ProjectDTO dto) {
        FullProfileResponse.ProjectDTO result = profileService.saveProject(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Project saved successfully", result));
    }

    @PutMapping({"/projects/{id}", "/project/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.ProjectDTO>> updateProject(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody FullProfileResponse.ProjectDTO dto) {
        dto.setId(id);
        FullProfileResponse.ProjectDTO result = profileService.saveProject(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Project updated successfully", result));
    }

    @DeleteMapping({"/projects/{id}", "/project/{id}"})
    public ResponseEntity<ApiResponse<Void>> deleteProject(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteProject(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Project deleted successfully", null));
    }

    // --- SKILL ENDPOINTS ---
    @GetMapping({"/skills", "/skill"})
    public ResponseEntity<ApiResponse<List<FullProfileResponse.SkillDTO>>> getSkills(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<FullProfileResponse.SkillDTO> list = profileService.getSkills(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Skills retrieved successfully", list));
    }

    @GetMapping({"/skills/{id}", "/skill/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.SkillDTO>> getSkillById(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        FullProfileResponse.SkillDTO result = profileService.getSkillById(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Skill retrieved successfully", result));
    }

    @PostMapping({"/skills", "/skill"})
    public ResponseEntity<ApiResponse<FullProfileResponse.SkillDTO>> saveSkill(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FullProfileResponse.SkillDTO dto) {
        FullProfileResponse.SkillDTO result = profileService.saveSkill(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Skill saved successfully", result));
    }

    @PutMapping({"/skills/{id}", "/skill/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.SkillDTO>> updateSkill(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody FullProfileResponse.SkillDTO dto) {
        dto.setId(id);
        FullProfileResponse.SkillDTO result = profileService.saveSkill(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Skill updated successfully", result));
    }

    @DeleteMapping({"/skills/{id}", "/skill/{id}"})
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
            @Valid @RequestBody FullProfileResponse.VolunteerDTO dto) {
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
    @GetMapping({"/honors", "/honor"})
    public ResponseEntity<ApiResponse<List<FullProfileResponse.HonorDTO>>> getHonors(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<FullProfileResponse.HonorDTO> list = profileService.getHonors(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Honors retrieved successfully", list));
    }

    @GetMapping({"/honors/{id}", "/honor/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.HonorDTO>> getHonorById(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        FullProfileResponse.HonorDTO result = profileService.getHonorById(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Honor retrieved successfully", result));
    }

    @PostMapping({"/honors", "/honor"})
    public ResponseEntity<ApiResponse<FullProfileResponse.HonorDTO>> saveHonor(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FullProfileResponse.HonorDTO dto) {
        FullProfileResponse.HonorDTO result = profileService.saveHonor(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Honor saved successfully", result));
    }

    @PutMapping({"/honors/{id}", "/honor/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.HonorDTO>> updateHonor(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody FullProfileResponse.HonorDTO dto) {
        dto.setId(id);
        FullProfileResponse.HonorDTO result = profileService.saveHonor(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Honor updated successfully", result));
    }

    @DeleteMapping({"/honors/{id}", "/honor/{id}"})
    public ResponseEntity<ApiResponse<Void>> deleteHonor(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteHonor(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Honor deleted successfully", null));
    }

    // --- PUBLICATION ENDPOINTS ---
    @GetMapping({"/publications", "/publication"})
    public ResponseEntity<ApiResponse<List<FullProfileResponse.PublicationDTO>>> getPublications(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<FullProfileResponse.PublicationDTO> list = profileService.getPublications(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Publications retrieved successfully", list));
    }

    @GetMapping({"/publications/{id}", "/publication/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.PublicationDTO>> getPublicationById(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        FullProfileResponse.PublicationDTO result = profileService.getPublicationById(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Publication retrieved successfully", result));
    }

    @PostMapping({"/publications", "/publication"})
    public ResponseEntity<ApiResponse<FullProfileResponse.PublicationDTO>> savePublication(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FullProfileResponse.PublicationDTO dto) {
        FullProfileResponse.PublicationDTO result = profileService.savePublication(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Publication saved successfully", result));
    }

    @PutMapping({"/publications/{id}", "/publication/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.PublicationDTO>> updatePublication(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody FullProfileResponse.PublicationDTO dto) {
        dto.setId(id);
        FullProfileResponse.PublicationDTO result = profileService.savePublication(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Publication updated successfully", result));
    }

    @DeleteMapping({"/publications/{id}", "/publication/{id}"})
    public ResponseEntity<ApiResponse<Void>> deletePublication(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deletePublication(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Publication deleted successfully", null));
    }

    // --- PATENT ENDPOINTS ---
    @GetMapping({"/patents", "/patent"})
    public ResponseEntity<ApiResponse<List<FullProfileResponse.PatentDTO>>> getPatents(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<FullProfileResponse.PatentDTO> list = profileService.getPatents(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Patents retrieved successfully", list));
    }

    @GetMapping({"/patents/{id}", "/patent/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.PatentDTO>> getPatentById(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        FullProfileResponse.PatentDTO result = profileService.getPatentById(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Patent retrieved successfully", result));
    }

    @PostMapping({"/patents", "/patent"})
    public ResponseEntity<ApiResponse<FullProfileResponse.PatentDTO>> savePatent(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FullProfileResponse.PatentDTO dto) {
        FullProfileResponse.PatentDTO result = profileService.savePatent(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Patent saved successfully", result));
    }

    @PutMapping({"/patents/{id}", "/patent/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.PatentDTO>> updatePatent(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody FullProfileResponse.PatentDTO dto) {
        dto.setId(id);
        FullProfileResponse.PatentDTO result = profileService.savePatent(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Patent updated successfully", result));
    }

    @DeleteMapping({"/patents/{id}", "/patent/{id}"})
    public ResponseEntity<ApiResponse<Void>> deletePatent(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deletePatent(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Patent deleted successfully", null));
    }

    // --- TEST SCORE ENDPOINTS ---
    @GetMapping({"/test-scores", "/test-score"})
    public ResponseEntity<ApiResponse<List<FullProfileResponse.TestScoreDTO>>> getTestScores(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<FullProfileResponse.TestScoreDTO> list = profileService.getTestScores(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Test scores retrieved successfully", list));
    }

    @GetMapping({"/test-scores/{id}", "/test-score/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.TestScoreDTO>> getTestScoreById(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        FullProfileResponse.TestScoreDTO result = profileService.getTestScoreById(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Test score retrieved successfully", result));
    }

    @PostMapping({"/test-scores", "/test-score"})
    public ResponseEntity<ApiResponse<FullProfileResponse.TestScoreDTO>> saveTestScore(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FullProfileResponse.TestScoreDTO dto) {
        FullProfileResponse.TestScoreDTO result = profileService.saveTestScore(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Test score saved successfully", result));
    }

    @PutMapping({"/test-scores/{id}", "/test-score/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.TestScoreDTO>> updateTestScore(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody FullProfileResponse.TestScoreDTO dto) {
        dto.setId(id);
        FullProfileResponse.TestScoreDTO result = profileService.saveTestScore(userPrincipal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.success("Test score updated successfully", result));
    }

    @DeleteMapping({"/test-scores/{id}", "/test-score/{id}"})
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
            @Valid @RequestBody FullProfileResponse.CourseDTO dto) {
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
            @Valid @RequestBody FullProfileResponse.OrganizationDTO dto) {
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
            @Valid @RequestBody FullProfileResponse.CareerBreakDTO dto) {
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

    // --- DOCUMENTS ENDPOINTS (RESUMES, CVS, PORTFOLIO DOCS) - MODULE 08 ---
    @GetMapping({"/documents", "/document"})
    public ResponseEntity<ApiResponse<List<FullProfileResponse.DocumentDTO>>> getDocuments(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<FullProfileResponse.DocumentDTO> list = profileService.getDocuments(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Documents retrieved successfully", list));
    }

    @GetMapping({"/documents/{id}", "/document/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.DocumentDTO>> getDocumentById(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        FullProfileResponse.DocumentDTO result = profileService.getDocumentById(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Document retrieved successfully", result));
    }

    @PostMapping(value = {"/documents", "/document"}, consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<FullProfileResponse.DocumentDTO>> uploadDocument(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file,
            @RequestParam(value = "category", required = false, defaultValue = "RESUME") String category,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "isPrimary", required = false, defaultValue = "false") Boolean isPrimary) {
        FullProfileResponse.DocumentDTO result = profileService.uploadDocument(
                userPrincipal.getUsername(), category, description, isPrimary, file);
        return ResponseEntity.ok(ApiResponse.success("Document uploaded successfully", result));
    }

    @PatchMapping({"/documents/{id}", "/document/{id}"})
    public ResponseEntity<ApiResponse<FullProfileResponse.DocumentDTO>> updateDocumentMetadata(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "isPrimary", required = false) Boolean isPrimary) {
        FullProfileResponse.DocumentDTO result = profileService.updateDocumentMetadata(
                userPrincipal.getUsername(), id, description, isPrimary);
        return ResponseEntity.ok(ApiResponse.success("Document metadata updated successfully", result));
    }

    @PutMapping({"/documents/{id}/primary", "/document/{id}/primary"})
    public ResponseEntity<ApiResponse<Void>> setPrimaryResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.setPrimaryResume(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Primary resume set successfully", null));
    }

    @GetMapping({"/documents/{id}/download", "/document/{id}/download"})
    public ResponseEntity<byte[]> downloadDocument(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        FullProfileResponse.DocumentDTO meta = profileService.getDocumentById(userPrincipal.getUsername(), id);
        byte[] content = profileService.downloadDocument(userPrincipal.getUsername(), id);

        String safeFilename = meta.getOriginalFilename() != null ? meta.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_") : "document.bin";

        return ResponseEntity.ok()
                .contentType(org.springframework.http.MediaType.parseMediaType(meta.getMimeType() != null ? meta.getMimeType() : "application/octet-stream"))
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeFilename + "\"")
                .header(org.springframework.http.HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .body(content);
    }

    @DeleteMapping({"/documents/{id}", "/document/{id}"})
    public ResponseEntity<ApiResponse<Void>> deleteDocument(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        profileService.deleteDocument(userPrincipal.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.success("Document deleted successfully", null));
    }
}

