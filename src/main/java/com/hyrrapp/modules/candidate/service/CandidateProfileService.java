package com.hyrrapp.modules.candidate.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.*;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;

import java.util.List;

public interface CandidateProfileService {

    CandidateProfileDto getMyProfile(UserPrincipal principal);

    CandidateProfileDto initializeMyProfile(UserPrincipal principal);

    CandidateProfileDto getCandidateProfile(Long candidateId, UserPrincipal principal);

    CandidateProfileDto getProfileByUserId(Long userId);

    CandidateProfileDto updateMyProfile(UserPrincipal principal, CandidateProfileUpdateRequest request);

    CandidateProfileDto updateMyVisibility(UserPrincipal principal, CandidateProfileVisibilityRequest request);

    ProfileCompletionResponse getMyCompleteness(UserPrincipal principal);

    // Privacy Settings
    CandidatePrivacySettingsDto getMyPrivacySettings(UserPrincipal principal);
    CandidatePrivacySettingsDto updateMyPrivacySettings(UserPrincipal principal, CandidatePrivacySettingsDto dto);

    // Recruitment Record Relationships
    List<CandidateApplicationSummaryDto> getMyApplications(UserPrincipal principal);
    CandidateApplicationSummaryDto getMyApplicationById(UserPrincipal principal, Long applicationId);

    // Skills
    List<CandidateSkillDto> getMySkills(UserPrincipal principal);
    CandidateSkillDto addSkill(UserPrincipal principal, CandidateSkillDto dto);
    CandidateSkillDto updateSkill(UserPrincipal principal, Long skillId, CandidateSkillDto dto);
    void deleteSkill(UserPrincipal principal, Long skillId);

    // Employment
    List<CandidateEmploymentDto> getMyEmploymentHistory(UserPrincipal principal);
    CandidateEmploymentDto addEmployment(UserPrincipal principal, CandidateEmploymentDto dto);
    CandidateEmploymentDto updateEmployment(UserPrincipal principal, Long id, CandidateEmploymentDto dto);
    void deleteEmployment(UserPrincipal principal, Long id);

    // Education
    List<CandidateEducationDto> getMyEducationHistory(UserPrincipal principal);
    CandidateEducationDto addEducation(UserPrincipal principal, CandidateEducationDto dto);
    CandidateEducationDto updateEducation(UserPrincipal principal, Long id, CandidateEducationDto dto);
    void deleteEducation(UserPrincipal principal, Long id);

    // Certifications
    List<CandidateCertificationDto> getMyCertifications(UserPrincipal principal);
    CandidateCertificationDto addCertification(UserPrincipal principal, CandidateCertificationDto dto);
    CandidateCertificationDto updateCertification(UserPrincipal principal, Long id, CandidateCertificationDto dto);
    void deleteCertification(UserPrincipal principal, Long id);

    // Projects
    List<CandidateProjectDto> getMyProjects(UserPrincipal principal);
    CandidateProjectDto addProject(UserPrincipal principal, CandidateProjectDto dto);
    CandidateProjectDto updateProject(UserPrincipal principal, Long id, CandidateProjectDto dto);
    void deleteProject(UserPrincipal principal, Long id);
}
