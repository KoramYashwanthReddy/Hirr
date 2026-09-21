package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminCompanyResponse {

    private Long id;
    private String name;
    private String domain;
    private String website;
    private String industry;
    private String companySize;
    private String email;
    private String phone;
    private String address;
    private String country;
    private String state;
    private String city;
    private String description;
    private String contactPersonName;
    private String contactJobTitle;
    private String contactEmail;
    private String contactPhone;
    private Boolean sendDirectMessage;
    private String status;
    private String verification;
    private String adminNotes;
    private Integer membersCount;
    private Integer jobsCount;
    private String legalRegisteredName;
    private String businessRegistrationNo;
    private String taxIdEin;
    private Integer foundedYear;
    private String companyType;
    private String socialLinkedin;
    private String socialTwitter;
    private String socialGithub;
    private Integer totalApplicationsCount;
    private Integer interviewsCount;
    private Integer hiresCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean deleted;
    private LocalDateTime deletedAt;
}
