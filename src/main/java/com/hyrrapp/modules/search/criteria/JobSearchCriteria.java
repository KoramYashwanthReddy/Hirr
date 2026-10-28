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
     * Category ID filter.
     */
    private Long categoryId;

    /**
     * Category Slug filter.
     */
    private String categorySlug;

    /**
     * Location Reference ID filter.
     */
    private Long locationId;

    /**
     * Specific skills list or comma-separated string.
     */
    private List<String> skills;

    /**
     * Canonical skill IDs.
     */
    private List<Long> skillIds;

    /**
     * Company name filter.
     */
    private String company;

    /**
     * Specific company ID constraint (for tenant or recruiter search scope).
     */
    private Long companyId;

    /**
     * Minimum salary filter (Integer or alias minSalary).
     */
    private Integer salaryMin;

    /**
     * Maximum salary filter (Integer or alias maxSalary).
     */
    private Integer salaryMax;

    /**
     * Min salary alias.
     */
    private Integer minSalary;

    /**
     * Max salary alias.
     */
    private Integer maxSalary;

    /**
     * Currency code (defaults to INR or USD).
     */
    @Builder.Default
    private String currency = "INR";

    /**
     * Compensation pay period (e.g., ANNUAL, MONTHLY, HOURLY).
     */
    private String payPeriod;

    /**
     * Minimum experience in years.
     */
    private Integer minExperience;

    /**
     * Maximum experience in years.
     */
    private Integer maxExperience;

    /**
     * Education requirement level.
     */
    private String educationLevel;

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
     * Featured job filter.
     */
    private Boolean isFeatured;

    /**
     * Sort criterion: RELEVANCE, NEWEST, OLDEST, SALARY_HIGH, SALARY_LOW, TITLE_ASC, TITLE_DESC, FEATURED.
     */
    @Builder.Default
    private String sort = "RELEVANCE";

    /**
     * Sort criterion alias (sortBy).
     */
    private String sortBy;

    /**
     * Sort direction: ASC, DESC.
     */
    private String sortDirection;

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

    public Integer getEffectiveSalaryMin() {
        if (minSalary != null) return minSalary;
        return salaryMin;
    }

    public Integer getEffectiveSalaryMax() {
        if (maxSalary != null) return maxSalary;
        return salaryMax;
    }

    public String getEffectiveSort() {
        if (sortBy != null && !sortBy.isBlank()) return sortBy.trim();
        if (sort != null && !sort.isBlank()) return sort.trim();
        return "RELEVANCE";
    }
}
