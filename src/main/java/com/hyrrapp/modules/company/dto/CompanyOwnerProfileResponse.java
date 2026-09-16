package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyOwnerProfileResponse {

    private Long userId;
    private String name;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String title;
    private String role;
    private String department;
    private String location;
    private String linkedinUrl;
    private String twitterUrl;
    private String githubUrl;
    private String websiteUrl;
    private String experience;
    private String bio;
    private List<String> skills;
    private String emergencyContactName;
    private String emergencyContactPhone;
    private String emergencyContactRelation;

    private Long companyId;
    private String companyName;
    private String companyHeadquarters;
    private String accessLevel;
    private String accountStatus;
    private String memberSinceFormatted;
}
