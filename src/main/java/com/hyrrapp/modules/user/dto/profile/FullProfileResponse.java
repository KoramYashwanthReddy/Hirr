package com.hyrrapp.modules.user.dto.profile;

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

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExperienceDTO {
        private Long id;
        private String title;
        private String employmentType;
        private String companyName;
        private String location;
        private String locationType;
        private Boolean currentlyWorking;
        private String startMonth;
        private Integer startYear;
        private String endMonth;
        private Integer endYear;
        private String description;
        private String skills;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EducationDTO {
        private Long id;
        private String school;
        private String degree;
        private String fieldOfStudy;
        private Integer startYear;
        private Integer endYear;
        private String grade;
        private String activities;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CertificationDTO {
        private Long id;
        private String name;
        private String issuingOrganization;
        private String issueMonth;
        private Integer issueYear;
        private String expirationMonth;
        private Integer expirationYear;
        private String credentialId;
        private String credentialUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProjectDTO {
        private Long id;
        private String name;
        private Boolean currentlyWorking;
        private String startMonth;
        private Integer startYear;
        private String endMonth;
        private Integer endYear;
        private String associatedWith;
        private String projectUrl;
        private String description;
        private String skills;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SkillDTO {
        private Long id;
        private String skillName;
        private String category;
        private Integer proficiency;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VolunteerDTO {
        private Long id;
        private String organization;
        private String role;
        private String cause;
        private Boolean currentlyVolunteering;
        private String startMonth;
        private Integer startYear;
        private String endMonth;
        private Integer endYear;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HonorDTO {
        private Long id;
        private String title;
        private String issuer;
        private String issueDate;
        private String associatedWith;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PublicationDTO {
        private Long id;
        private String title;
        private String publisher;
        private String publicationDate;
        private String authors;
        private String publicationUrl;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PatentDTO {
        private Long id;
        private String title;
        private String patentOffice;
        private String patentNumber;
        private String issueDate;
        private String patentUrl;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TestScoreDTO {
        private Long id;
        private String title;
        private String score;
        private String testDate;
        private String associatedWith;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CourseDTO {
        private Long id;
        private String courseName;
        private String courseNumber;
        private String associatedWith;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrganizationDTO {
        private Long id;
        private String organizationName;
        private String positionHeld;
        private Boolean currentlyMember;
        private String startDate;
        private String endDate;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CareerBreakDTO {
        private Long id;
        private String breakType;
        private String location;
        private String startDate;
        private String endDate;
        private String description;
    }
}
