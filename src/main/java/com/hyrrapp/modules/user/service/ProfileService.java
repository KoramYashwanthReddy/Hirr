package com.hyrrapp.modules.user.service;

import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.dto.profile.ProfileRequests;

import java.util.List;

public interface ProfileService {

    FullProfileResponse getFullProfile(String email);
    FullProfileResponse getFullProfileByUserId(Long userId);
    FullProfileResponse getFullProfileByUserId(Long userId, com.hyrrapp.modules.auth.security.UserPrincipal viewerPrincipal);

    // Primary Section Updates
    FullProfileResponse updateHeaderIntro(String email, ProfileRequests.HeaderIntroRequest request);
    FullProfileResponse updateAbout(String email, ProfileRequests.AboutRequest request);
    FullProfileResponse updateContactInfo(String email, ProfileRequests.ContactInfoRequest request);
    FullProfileResponse updatePreferences(String email, ProfileRequests.PreferencesRequest request);
    FullProfileResponse updateCustomUrl(String email, ProfileRequests.CustomUrlRequest request);
    FullProfileResponse updateCauses(String email, List<String> causes);
    FullProfileResponse updateProfilePhoto(String email, String photoUrl);
    FullProfileResponse updateCoverPhoto(String email, String coverPhotoUrl);

    // Section CRUD: Experience
    FullProfileResponse.ExperienceDTO saveExperience(String email, FullProfileResponse.ExperienceDTO dto);
    void deleteExperience(String email, Long id);

    // Section CRUD: Education
    FullProfileResponse.EducationDTO saveEducation(String email, FullProfileResponse.EducationDTO dto);
    void deleteEducation(String email, Long id);

    // Section CRUD: Certification
    FullProfileResponse.CertificationDTO saveCertification(String email, FullProfileResponse.CertificationDTO dto);
    void deleteCertification(String email, Long id);

    // Section CRUD: Project
    FullProfileResponse.ProjectDTO saveProject(String email, FullProfileResponse.ProjectDTO dto);
    void deleteProject(String email, Long id);

    // Section CRUD: Skill
    FullProfileResponse.SkillDTO saveSkill(String email, FullProfileResponse.SkillDTO dto);
    void deleteSkill(String email, Long id);

    // Section CRUD: Volunteer
    FullProfileResponse.VolunteerDTO saveVolunteer(String email, FullProfileResponse.VolunteerDTO dto);
    void deleteVolunteer(String email, Long id);

    // Section CRUD: Honor
    FullProfileResponse.HonorDTO saveHonor(String email, FullProfileResponse.HonorDTO dto);
    void deleteHonor(String email, Long id);

    // Section CRUD: Publication
    FullProfileResponse.PublicationDTO savePublication(String email, FullProfileResponse.PublicationDTO dto);
    void deletePublication(String email, Long id);

    // Section CRUD: Patent
    FullProfileResponse.PatentDTO savePatent(String email, FullProfileResponse.PatentDTO dto);
    void deletePatent(String email, Long id);

    // Section CRUD: TestScore
    FullProfileResponse.TestScoreDTO saveTestScore(String email, FullProfileResponse.TestScoreDTO dto);
    void deleteTestScore(String email, Long id);

    // Section CRUD: Course
    FullProfileResponse.CourseDTO saveCourse(String email, FullProfileResponse.CourseDTO dto);
    void deleteCourse(String email, Long id);

    // Section CRUD: Organization
    FullProfileResponse.OrganizationDTO saveOrganization(String email, FullProfileResponse.OrganizationDTO dto);
    void deleteOrganization(String email, Long id);

    // Section CRUD: CareerBreak
    FullProfileResponse.CareerBreakDTO saveCareerBreak(String email, FullProfileResponse.CareerBreakDTO dto);
    void deleteCareerBreak(String email, Long id);
}
