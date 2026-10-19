package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCompanyProfileRequest {

    @Size(max = 255, message = "Company name must not exceed 255 characters")
    private String name;

    @Size(max = 255, message = "Legal registered name must not exceed 255 characters")
    private String legalRegisteredName;

    @Size(max = 500, message = "Tagline must not exceed 500 characters")
    private String tagline;

    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    @Size(max = 255, message = "Industry must not exceed 255 characters")
    private String industry;

    @Size(max = 255, message = "Company size must not exceed 255 characters")
    private String companySize;

    @Min(value = 1800, message = "Founded year must be 1800 or later")
    @Max(value = 2100, message = "Founded year must not exceed 2100")
    private Integer foundedYear;

    @Size(max = 100, message = "Company type must not exceed 100 characters")
    private String companyType;

    @Size(max = 255, message = "Website must not exceed 255 characters")
    private String website;

    @Email(message = "Company email must be a valid email address")
    @Size(max = 255, message = "Email must not exceed 255 characters")
    private String email;

    @Size(max = 30, message = "Phone must not exceed 30 characters")
    private String phone;

    @Size(max = 255, message = "Address must not exceed 255 characters")
    private String address;

    @Size(max = 255, message = "City must not exceed 255 characters")
    private String city;

    @Size(max = 255, message = "State must not exceed 255 characters")
    private String state;

    @Size(max = 255, message = "Country must not exceed 255 characters")
    private String country;

    @Size(max = 50, message = "Postal code must not exceed 50 characters")
    private String postalCode;

    @Size(max = 100, message = "Business registration number must not exceed 100 characters")
    private String businessRegistrationNo;

    @Size(max = 100, message = "Tax ID / EIN must not exceed 100 characters")
    private String taxIdEin;

    @Size(max = 255, message = "LinkedIn URL must not exceed 255 characters")
    private String linkedinUrl;

    @Size(max = 255, message = "Twitter URL must not exceed 255 characters")
    private String twitterUrl;

    @Size(max = 255, message = "Instagram URL must not exceed 255 characters")
    private String instagramUrl;

    @Size(max = 255, message = "YouTube URL must not exceed 255 characters")
    private String youtubeUrl;

    @Size(max = 255, message = "GitHub URL must not exceed 255 characters")
    private String githubUrl;

    @Size(max = 255, message = "Facebook URL must not exceed 255 characters")
    private String facebookUrl;

    @Pattern(regexp = "^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$", message = "Primary brand color must be a valid hex color code (e.g. #2563EB)")
    private String primaryBrandColor;

    @Pattern(regexp = "^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$", message = "Secondary brand color must be a valid hex color code (e.g. #0F172A)")
    private String secondaryBrandColor;

    @Size(max = 2048, message = "Logo URL must not exceed 2048 characters")
    private String logoUrl;

    @Size(max = 2048, message = "Banner URL must not exceed 2048 characters")
    private String bannerUrl;
}
