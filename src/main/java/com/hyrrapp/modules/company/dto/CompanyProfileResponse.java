package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyProfileResponse {

    private Long companyId;
    private String name;
    private String legalRegisteredName;
    private String tagline;
    private String description;
    private String industry;
    private String companySize;
    private String foundedOnFormatted;
    private String companyType;
    private String website;
    private String email;
    private String phone;
    private String headquarters;
    private String linkedinUrl;
    private String twitterUrl;
    private String githubUrl;
    private String websiteUrl;
    private String instagramUrl;
    private String youtubeUrl;
    private String verificationStatus;
    private String verifiedDateFormatted;

    private Integer activeJobsCount;
    private Integer totalApplicationsCount;
    private Integer scheduledInterviewsCount;
    private Integer teamMembersCount;

    private String logoUrl;
    private String bannerUrl;

    // Follow & Network Integration (Module 04)
    private String profileType;
    private Boolean followEligible;
    private Boolean isFollowing;
    private Long followerCount;
    private Long followingCount;
}
