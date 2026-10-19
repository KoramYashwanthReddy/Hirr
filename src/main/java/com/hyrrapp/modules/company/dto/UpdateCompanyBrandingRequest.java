package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCompanyBrandingRequest {

    @Size(max = 500, message = "Tagline must not exceed 500 characters")
    private String tagline;

    @Pattern(regexp = "^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$", message = "Primary brand color must be a valid hex color code (e.g. #2563EB)")
    private String primaryBrandColor;

    @Pattern(regexp = "^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$", message = "Secondary brand color must be a valid hex color code (e.g. #0F172A)")
    private String secondaryBrandColor;

    @Size(max = 255, message = "LinkedIn URL must not exceed 255 characters")
    @Pattern(regexp = "^(https?://.*)?$", message = "LinkedIn URL must use http or https protocol")
    private String linkedinUrl;

    @Size(max = 255, message = "Twitter URL must not exceed 255 characters")
    @Pattern(regexp = "^(https?://.*)?$", message = "Twitter URL must use http or https protocol")
    private String twitterUrl;

    @Size(max = 255, message = "Instagram URL must not exceed 255 characters")
    @Pattern(regexp = "^(https?://.*)?$", message = "Instagram URL must use http or https protocol")
    private String instagramUrl;

    @Size(max = 255, message = "YouTube URL must not exceed 255 characters")
    @Pattern(regexp = "^(https?://.*)?$", message = "YouTube URL must use http or https protocol")
    private String youtubeUrl;

    @Size(max = 255, message = "GitHub URL must not exceed 255 characters")
    @Pattern(regexp = "^(https?://.*)?$", message = "GitHub URL must use http or https protocol")
    private String githubUrl;

    @Size(max = 255, message = "Facebook URL must not exceed 255 characters")
    @Pattern(regexp = "^(https?://.*)?$", message = "Facebook URL must use http or https protocol")
    private String facebookUrl;

    @Size(max = 255, message = "Website URL must not exceed 255 characters")
    @Pattern(regexp = "^(https?://.*)?$", message = "Website URL must use http or https protocol")
    private String websiteUrl;

    @Size(max = 2048, message = "Logo URL must not exceed 2048 characters")
    private String logoUrl;

    @Size(max = 2048, message = "Banner URL must not exceed 2048 characters")
    private String bannerUrl;
}
