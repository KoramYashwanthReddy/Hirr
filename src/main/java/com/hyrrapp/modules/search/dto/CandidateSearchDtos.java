package com.hyrrapp.modules.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class CandidateSearchDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CandidateSearchResponse {
        private String query;
        private Map<String, CategorySearchResult> categories;
        private int page;
        private int size;
        private long totalCount;
        private String serverTiming;
        private Double executionDurationMs;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategorySearchResult {
        private List<?> items;
        private long total;
        private int page;
        private int size;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobSearchResultDto {
        private Long id;
        private String title;
        private String company;
        private String companyLogo;
        private String location;
        private String workMode;
        private String employmentType;
        private String salaryRange;
        private String experienceLevel;
        private List<String> skills;
        private String postedDate;
        private Boolean isEasyApply;
        private Boolean isPremium;
        private String status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CompanySearchResultDto {
        private Long id;
        private String name;
        private String logoUrl;
        private String industry;
        private String location;
        private String description;
        private Long activeJobsCount;
        private String verificationStatus;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PeopleSearchResultDto {
        private Long id;
        private String name;
        private String headline;
        private String location;
        private String photoUrl;
        private List<String> skills;
        private String currentCompany;
        private Integer experienceYears;
        private String connectionDegree;
        private Double matchScore;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SkillSearchResultDto {
        private Long id;
        private String name;
        private String category;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TemplateSearchResultDto {
        private String key;
        private String name;
        private String score;
        private String roleTitle;
        private String category;
        private List<String> matchedSkills;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SearchSuggestionsResponse {
        private String query;
        private Map<String, List<?>> suggestions;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentSearchDto {
        private Long id;
        private String query;
        private String category;
        private LocalDateTime createdAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentSearchRequest {
        private String query;
        private String category;
    }
}
