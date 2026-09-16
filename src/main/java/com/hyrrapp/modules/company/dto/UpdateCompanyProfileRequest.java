package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCompanyProfileRequest {

    private String name;
    private String legalRegisteredName;
    private String tagline;
    private String description;
    private String industry;
    private String companySize;
    private Integer foundedYear;
    private String companyType;
    private String website;
    private String email;
    private String phone;
    private String address;
    private String city;
    private String state;
    private String country;
    private String linkedinUrl;
    private String twitterUrl;
    private String instagramUrl;
    private String youtubeUrl;
    private String logoUrl;
    private String bannerUrl;
}
