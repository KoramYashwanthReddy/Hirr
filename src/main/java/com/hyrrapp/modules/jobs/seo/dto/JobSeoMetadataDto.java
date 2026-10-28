package com.hyrrapp.modules.jobs.seo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Encapsulates SEO page metadata, Open Graph, Twitter Cards, canonical URL, and indexation controls.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSeoMetadataDto {

    private Long jobId;
    private String title;
    private String pageTitle;
    private String metaDescription;
    private String canonicalUrl;
    private String robotsDirective; // "index, follow" vs "noindex, follow" or "noindex, nofollow"
    private boolean isIndexable;

    // Open Graph
    private String ogTitle;
    private String ogDescription;
    private String ogType; // "article" or "website"
    private String ogUrl;
    private String ogSiteName;
    private String ogImage;

    // Twitter Card
    private String twitterCard; // "summary_large_image" or "summary"
    private String twitterTitle;
    private String twitterDescription;
    private String twitterImage;

    // Schema.org JobPosting JSON-LD (clean, injection-safe)
    private String structuredDataJsonLd;

    // Employer & Location summary
    private String companyName;
    private String location;
    private String employmentType;
    private String salaryDisplay;
    private String status;
}
