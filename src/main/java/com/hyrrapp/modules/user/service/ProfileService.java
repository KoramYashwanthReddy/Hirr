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
    FullProfileResponse saveInitialProfile(String email, ProfileRequests.InitialProfileRequest request);
    FullProfileResponse updateAbout(String email, ProfileRequests.AboutRequest request);
    FullProfileResponse updateContactInfo(String email, ProfileRequests.ContactInfoRequest request);
    FullProfileResponse updatePreferences(String email, ProfileRequests.PreferencesRequest request);
    FullProfileResponse updateCustomUrl(String email, ProfileRequests.CustomUrlRequest request);
    FullProfileResponse updateCauses(String email, List<String> causes);
    FullProfileResponse updateProfilePhoto(String email, String photoUrl);
    FullProfileResponse updateCoverPhoto(String email, String coverPhotoUrl);

    // Section CRUD: Experience
    List<FullProfileResponse.ExperienceDTO> getExperiences(String email);
    FullProfileResponse.ExperienceDTO getExperienceById(String email, Long id);
    FullProfileResponse.ExperienceDTO saveExperience(String email, FullProfileResponse.ExperienceDTO dto);
    void deleteExperience(String email, Long id);

    // Section CRUD: Education
    List<FullProfileResponse.EducationDTO> getEducations(String email);
    FullProfileResponse.EducationDTO getEducationById(String email, Long id);
    FullProfileResponse.EducationDTO saveEducation(String email, FullProfileResponse.EducationDTO dto);
    void deleteEducation(String email, Long id);

    // Section CRUD: Certification
    List<FullProfileResponse.CertificationDTO> getCertifications(String email);
    FullProfileResponse.CertificationDTO getCertificationById(String email, Long id);
    FullProfileResponse.CertificationDTO saveCertification(String email, FullProfileResponse.CertificationDTO dto);
    void deleteCertification(String email, Long id);

    // Section CRUD: Project
    List<FullProfileResponse.ProjectDTO> getProjects(String email);
    FullProfileResponse.ProjectDTO getProjectById(String email, Long id);
    FullProfileResponse.ProjectDTO saveProject(String email, FullProfileResponse.ProjectDTO dto);
    void deleteProject(String email, Long id);

    // Section CRUD: Skill
    List<FullProfileResponse.SkillDTO> getSkills(String email);
    FullProfileResponse.SkillDTO getSkillById(String email, Long id);
    FullProfileResponse.SkillDTO saveSkill(String email, FullProfileResponse.SkillDTO dto);
    void deleteSkill(String email, Long id);

    // Section CRUD: Volunteer
    FullProfileResponse.VolunteerDTO saveVolunteer(String email, FullProfileResponse.VolunteerDTO dto);
    void deleteVolunteer(String email, Long id);

    // Section CRUD: Honor
    List<FullProfileResponse.HonorDTO> getHonors(String email);
    FullProfileResponse.HonorDTO getHonorById(String email, Long id);
    FullProfileResponse.HonorDTO saveHonor(String email, FullProfileResponse.HonorDTO dto);
    void deleteHonor(String email, Long id);

    // Section CRUD: Publication
    List<FullProfileResponse.PublicationDTO> getPublications(String email);
    FullProfileResponse.PublicationDTO getPublicationById(String email, Long id);
    FullProfileResponse.PublicationDTO savePublication(String email, FullProfileResponse.PublicationDTO dto);
    void deletePublication(String email, Long id);

    // Section CRUD: Patent
    List<FullProfileResponse.PatentDTO> getPatents(String email);
    FullProfileResponse.PatentDTO getPatentById(String email, Long id);
    FullProfileResponse.PatentDTO savePatent(String email, FullProfileResponse.PatentDTO dto);
    void deletePatent(String email, Long id);

    // Section CRUD: TestScore
    List<FullProfileResponse.TestScoreDTO> getTestScores(String email);
    FullProfileResponse.TestScoreDTO getTestScoreById(String email, Long id);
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

    // Section CRUD: Documents (Resumes, CVs, Portfolio Docs) - Module 08
    List<FullProfileResponse.DocumentDTO> getDocuments(String email);
    FullProfileResponse.DocumentDTO getDocumentById(String email, Long id);
    FullProfileResponse.DocumentDTO uploadDocument(String email, String category, String description, Boolean isPrimary, org.springframework.web.multipart.MultipartFile file);
    FullProfileResponse.DocumentDTO updateDocumentMetadata(String email, Long id, String description, Boolean isPrimary);
    byte[] downloadDocument(String email, Long id);
    void setPrimaryResume(String email, Long id);
    void deleteDocument(String email, Long id);

    // Section Preferences & Recruiter Availability - Module 09
    FullProfileResponse.JobPreferenceDTO getJobPreferences(String email);
    FullProfileResponse.JobPreferenceDTO updateJobPreferences(String email, ProfileRequests.PreferencesRequest request);
    FullProfileResponse.JobPreferenceDTO updateCareerPreferences(String email, ProfileRequests.CareerPreferencesRequest request);
    FullProfileResponse.JobPreferenceDTO updateJobCharacteristics(String email, ProfileRequests.JobCharacteristicsRequest request);
    FullProfileResponse.JobPreferenceDTO updateCompensationPreferences(String email, ProfileRequests.CompensationPreferencesRequest request);
    FullProfileResponse.JobPreferenceDTO updateAvailabilityPreferences(String email, ProfileRequests.AvailabilityPreferencesRequest request);
    FullProfileResponse.JobPreferenceDTO updateRecruiterContactPreferences(String email, ProfileRequests.RecruiterContactPreferencesRequest request);
    List<String> getCareerGoals(String email);
    List<String> updateCareerGoals(String email, List<String> goals);
}

