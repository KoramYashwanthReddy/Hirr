package com.hyrrapp.modules.search.criteria;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Encapsulates job discovery search criteria and multi-facet filtering parameters.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSearchCriteria {

    /**
     * Free text search query matching job title, skills, company name, location, and description.
     */
    private String query;

    /**
     * Location filter (city, region, country, or "Remote").
     */
    private String location;

    /**
     * Workplace arrangements: Remote, Hybrid, On-site.
     */
    private List<String> workplace;

    /**
     * Primary workplace single-string parameter for backward-compatibility.
     */
    private String workMode;

    /**
     * Employment types: Full-time, Part-time, Contract, Internship.
     */
    private List<String> employmentTypes;

    /**
     * Single employment type string.
     */
    private String employmentType;

    /**
     * Experience levels: Entry-level, Mid-Senior level, Lead / Staff, Director / Executive.
     */
    private List<String> experienceLevels;

    /**
     * Single experience level string.
     */
    private String experienceLevel;

    /**
     * Department / Functional area (e.g. Engineering, Design, Product).
     */
    private String department;

    /**
     * Specific skills list or comma-separated string.
     */
    private List<String> skills;

    /**
     * Company name filter.
     */
    private String company;

    /**
     * Specific company ID constraint (for tenant or recruiter search scope).
     */
    private Long companyId;

    /**
     * Minimum salary filter.
     */
    private Integer salaryMin;

    /**
     * Maximum salary filter.
     */
    private Integer salaryMax;

    /**
     * Currency code (defaults to INR or USD).
     */
    @Builder.Default
    private String currency = "INR";

    /**
     * Recency filter in days (e.g. 1 for 24h, 7 for past week, 30 for past month).
     */
    private Integer postedWithin;

    /**
     * Publication status (default ACTIVE).
     */
    @Builder.Default
    private String status = "ACTIVE";

    /**
     * Easy Apply flag.
     */
    private Boolean easyApply;

    /**
     * Early applicant filter (< 10 applicants).
     */
    private Boolean under10Applicants;

    /**
     * Sort criterion: RELEVANCE, NEWEST, APPLICANTS, SALARY_HIGH, SALARY_LOW.
     */
    @Builder.Default
    private String sort = "RELEVANCE";

    /**
     * Pagination page number (0-indexed).
     */
    @Builder.Default
    private int page = 0;

    /**
     * Page size (default 20, max 50).
     */
    @Builder.Default
    private int size = 20;
}
