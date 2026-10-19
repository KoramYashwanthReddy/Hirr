package com.hyrrapp.modules.user.dto.profile;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FullProfileResponse {

    private Long userId;
    private String email;
    private String fullName;
    private String firstName;
    private String lastName;
    private String additionalName;
    private String pronouns;
    private String headline;
    private String industry;
    private String currentPosition;
    private String country;
    private String state;
    private String city;
    private String phone;
    private String phoneType;
    private String profilePhotoUrl;
    private String coverPhotoUrl;
    private String aboutSummary;
    private String customUrl;
    private Boolean publicVisibility;
    private Boolean shareUpdates;
    private Boolean recruiterSignal;
    private String websiteUrl;
    private String websiteType;
    private String instantMessaging;
    private String birthdayMonth;
    private String birthdayDay;
    private String address;

    // Follow & Network Integration (Module 04)
    private String profileType;
    private Boolean followEligible;
    private Boolean isFollowing;
    private Long followerCount;
    private Long followingCount;

    // Section lists
    private List<ExperienceDTO> experiences;
    private List<EducationDTO> educations;
    private List<CertificationDTO> certifications;
    private List<ProjectDTO> projects;
    private List<SkillDTO> skills;
    private List<VolunteerDTO> volunteers;
    private List<HonorDTO> honors;
    private List<PublicationDTO> publications;
    private List<PatentDTO> patents;
    private List<TestScoreDTO> testScores;
    private List<CourseDTO> courses;
    private List<OrganizationDTO> organizations;
    private List<String> causes;
    private List<CareerBreakDTO> careerBreaks;
    private List<DocumentDTO> documents;
    private JobPreferenceDTO jobPreferences;
    private List<String> careerGoals;

    // Profile Completion & Missing Section Guidance (Module 20)
    private Integer profileCompletionPercentage;
    private List<String> incompleteSections;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExperienceDTO {
        private Long id;

        @Size(max = 100, message = "Title must not exceed 100 characters")
        private String title;

        @Size(max = 100, message = "Employment type must not exceed 100 characters")
        private String employmentType;

        @Size(max = 100, message = "Company name must not exceed 100 characters")
        private String companyName;

        @Size(max = 100, message = "Location must not exceed 100 characters")
        private String location;

        @Size(max = 50, message = "Location type must not exceed 50 characters")
        private String locationType;

        private Boolean currentlyWorking;

        @Size(max = 20, message = "Start month must not exceed 20 characters")
        private String startMonth;

        private Integer startYear;

        @Size(max = 20, message = "End month must not exceed 20 characters")
        private String endMonth;

        private Integer endYear;

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        private String description;

        @Size(max = 500, message = "Skills must not exceed 500 characters")
        private String skills;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EducationDTO {
        private Long id;

        @Size(max = 150, message = "School name must not exceed 150 characters")
        private String school;

        @Size(max = 100, message = "Degree must not exceed 100 characters")
        private String degree;

        @Size(max = 100, message = "Field of study must not exceed 100 characters")
        private String fieldOfStudy;

        private Integer startYear;
        private Integer endYear;

        @Size(max = 50, message = "Grade must not exceed 50 characters")
        private String grade;

        @Size(max = 500, message = "Activities must not exceed 500 characters")
        private String activities;

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CertificationDTO {
        private Long id;

        @Size(max = 150, message = "Certification name must not exceed 150 characters")
        private String name;

        @Size(max = 150, message = "Issuing organization must not exceed 150 characters")
        private String issuingOrganization;

        @Size(max = 20, message = "Issue month must not exceed 20 characters")
        private String issueMonth;

        private Integer issueYear;

        @Size(max = 20, message = "Expiration month must not exceed 20 characters")
        private String expirationMonth;

        private Integer expirationYear;

        @Size(max = 100, message = "Credential ID must not exceed 100 characters")
        private String credentialId;

        @Size(max = 500, message = "Credential URL must not exceed 500 characters")
        private String credentialUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProjectDTO {
        private Long id;

        @Size(max = 150, message = "Project name must not exceed 150 characters")
        private String name;

        private Boolean currentlyWorking;

        @Size(max = 20, message = "Start month must not exceed 20 characters")
        private String startMonth;

        private Integer startYear;

        @Size(max = 20, message = "End month must not exceed 20 characters")
        private String endMonth;

        private Integer endYear;

        @Size(max = 150, message = "Associated with must not exceed 150 characters")
        private String associatedWith;

        @Size(max = 500, message = "Project URL must not exceed 500 characters")
        private String projectUrl;

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        private String description;

        @Size(max = 500, message = "Skills must not exceed 500 characters")
        private String skills;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SkillDTO {
        private Long id;

        @Size(max = 100, message = "Skill name must not exceed 100 characters")
        private String skillName;

        @Size(max = 100, message = "Category must not exceed 100 characters")
        private String category;

        @Min(value = 1, message = "Proficiency must be at least 1")
        @Max(value = 10, message = "Proficiency must not exceed 10")
        private Integer proficiency;

        private Boolean primary;

        @Size(max = 30, message = "Proficiency level must not exceed 30 characters")
        private String proficiencyLevel;

        private Double yearsOfExperience;

        @Size(max = 30, message = "Verified status must not exceed 30 characters")
        private String verifiedStatus;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VolunteerDTO {
        private Long id;

        @Size(max = 150, message = "Organization must not exceed 150 characters")
        private String organization;

        @Size(max = 100, message = "Role must not exceed 100 characters")
        private String role;

        @Size(max = 100, message = "Cause must not exceed 100 characters")
        private String cause;

        private Boolean currentlyVolunteering;

        @Size(max = 20, message = "Start month must not exceed 20 characters")
        private String startMonth;

        private Integer startYear;

        @Size(max = 20, message = "End month must not exceed 20 characters")
        private String endMonth;

        private Integer endYear;

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HonorDTO {
        private Long id;

        @Size(max = 150, message = "Title must not exceed 150 characters")
        private String title;

        @Size(max = 150, message = "Issuer must not exceed 150 characters")
        private String issuer;

        @Size(max = 50, message = "Issue date must not exceed 50 characters")
        private String issueDate;

        @Size(max = 150, message = "Associated with must not exceed 150 characters")
        private String associatedWith;

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PublicationDTO {
        private Long id;

        @Size(max = 200, message = "Title must not exceed 200 characters")
        private String title;

        @Size(max = 150, message = "Publisher must not exceed 150 characters")
        private String publisher;

        @Size(max = 50, message = "Publication date must not exceed 50 characters")
        private String publicationDate;

        @Size(max = 255, message = "Authors must not exceed 255 characters")
        private String authors;

        @Size(max = 500, message = "Publication URL must not exceed 500 characters")
        private String publicationUrl;

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PatentDTO {
        private Long id;

        @Size(max = 200, message = "Title must not exceed 200 characters")
        private String title;

        @Size(max = 100, message = "Patent office must not exceed 100 characters")
        private String patentOffice;

        @Size(max = 100, message = "Patent number must not exceed 100 characters")
        private String patentNumber;

        @Size(max = 50, message = "Issue date must not exceed 50 characters")
        private String issueDate;

        @Size(max = 500, message = "Patent URL must not exceed 500 characters")
        private String patentUrl;

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TestScoreDTO {
        private Long id;

        @Size(max = 150, message = "Title must not exceed 150 characters")
        private String title;

        @Size(max = 50, message = "Score must not exceed 50 characters")
        private String score;

        @Size(max = 50, message = "Test date must not exceed 50 characters")
        private String testDate;

        @Size(max = 150, message = "Associated with must not exceed 150 characters")
        private String associatedWith;

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CourseDTO {
        private Long id;

        @Size(max = 150, message = "Course name must not exceed 150 characters")
        private String courseName;

        @Size(max = 50, message = "Course number must not exceed 50 characters")
        private String courseNumber;

        @Size(max = 150, message = "Associated with must not exceed 150 characters")
        private String associatedWith;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrganizationDTO {
        private Long id;

        @Size(max = 150, message = "Organization name must not exceed 150 characters")
        private String organizationName;

        @Size(max = 100, message = "Position held must not exceed 100 characters")
        private String positionHeld;

        private Boolean currentlyMember;

        @Size(max = 50, message = "Start date must not exceed 50 characters")
        private String startDate;

        @Size(max = 50, message = "End date must not exceed 50 characters")
        private String endDate;

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CareerBreakDTO {
        private Long id;

        @Size(max = 100, message = "Break type must not exceed 100 characters")
        private String breakType;

        @Size(max = 100, message = "Location must not exceed 100 characters")
        private String location;

        @Size(max = 50, message = "Start date must not exceed 50 characters")
        private String startDate;

        @Size(max = 50, message = "End date must not exceed 50 characters")
        private String endDate;

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocumentDTO {
        private Long id;
        private String originalFilename;
        private String category;
        private String mimeType;
        private Long fileSize;
        private String fileChecksum;
        private Boolean primary;
        private String description;
        private String createdAt;
        private String updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobPreferenceDTO {
        private Long id;
        private String jobCategory;
        private java.util.Set<String> desiredJobTitles;
        private java.util.Set<String> workModes;
        private java.util.Set<String> preferredLocations;
        private java.util.Set<String> employmentTypes;
        private String careerObjective;
        private String targetIndustry;
        private String preferredSeniority;
        private Boolean willingToRelocate;
        private String workAuthorization;
        private java.math.BigDecimal salaryMin;
        private java.math.BigDecimal salaryMax;
        private String salaryCurrency;
        private String compensationPeriod;
        private String expectedSalary;
        private Boolean preferNotToSpecifySalary;
        private String noticePeriod;
        private String startDate;
        private String jobSearchStatus;
        private String visibility;
        private Boolean recruiterSignal;
        private String recruiterAvailability;
        private String preferredContactMethod;
        private String availableTimeWindow;
        private String timeZone;
        private String contactPhone;
        private String availabilityNotes;
        private java.util.List<String> careerGoals;
    }
}
