package com.hyrrapp.modules.recommendation.criteria;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.recommendation.enums.RecommendationSortField;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;

/**
 * Enterprise validator and normalizer for recommendation search, filtering, sorting, and pagination.
 * Enforces bounded parameters, range sanity, SQL-safe allowlisting, and deterministic tie-breaker sorting.
 */
@Component
@Slf4j
public class RecommendationSearchFilterValidator {

    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 50;
    public static final int MAX_QUERY_LENGTH = 100;

    private static final Map<String, RecommendationSortField> SORT_ALIASES = Map.of(
            "score", RecommendationSortField.MATCH_SCORE,
            "compatibility", RecommendationSortField.MATCH_SCORE,
            "newest", RecommendationSortField.RECENT,
            "created_at", RecommendationSortField.RECENT,
            "salary", RecommendationSortField.SALARY_DESC,
            "salary_low", RecommendationSortField.SALARY_ASC,
            "name", RecommendationSortField.COMPANY,
            "headline", RecommendationSortField.TITLE
    );

    /**
     * Sanitizes and cleans free-text search queries.
     * Trims whitespace, eliminates control characters/scripts, and enforces length bounds.
     */
    public String sanitizeSearchQuery(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        String cleaned = query.replaceAll("<script\\b[^<]*(?:(?!<\\/script>)<[^<]*)*<\\/script>", "");
        cleaned = cleaned.replaceAll("[<>]", "");
        cleaned = cleaned.replaceAll("[\\p{Cntrl}&&[^\r\n\t]]", "").trim();
        if (cleaned.length() > MAX_QUERY_LENGTH) {
            log.debug("Truncating search query from {} to {} characters", cleaned.length(), MAX_QUERY_LENGTH);
            cleaned = cleaned.substring(0, MAX_QUERY_LENGTH).trim();
        }
        return cleaned.isEmpty() ? null : cleaned;
    }

    public String normalizeSearchQuery(String query) {
        return sanitizeSearchQuery(query);
    }

    /**
     * Validates salary filter range.
     */
    public void validateSalaryRange(BigDecimal minSalary, BigDecimal maxSalary) {
        if (minSalary != null && minSalary.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Minimum salary cannot be negative");
        }
        if (maxSalary != null && maxSalary.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Maximum salary cannot be negative");
        }
        if (minSalary != null && maxSalary != null && minSalary.compareTo(maxSalary) > 0) {
            throw new BadRequestException("Minimum salary cannot exceed maximum salary");
        }
    }

    /**
     * Validates candidate experience filter range.
     */
    public void validateCandidateExperienceRange(Double minExperience, Double maxExperience) {
        validateExperienceRange(minExperience, maxExperience);
    }

    public void validateExperienceRange(Double minExperience, Double maxExperience) {
        if (minExperience != null && minExperience < 0.0) {
            throw new BadRequestException("Minimum experience cannot be negative");
        }
        if (maxExperience != null && maxExperience < 0.0) {
            throw new BadRequestException("Maximum experience cannot be negative");
        }
        if (minExperience != null && maxExperience != null && minExperience > maxExperience) {
            throw new BadRequestException("Minimum experience cannot exceed maximum experience");
        }
    }

    /**
     * Validates match score threshold (0-100).
     */
    public void validateMatchScore(Integer minScore) {
        if (minScore != null && (minScore < 0 || minScore > 100)) {
            throw new BadRequestException("Match score threshold must be between 0 and 100");
        }
    }

    /**
     * Validates bounded selection counts to prevent DoS.
     */
    public void validateFilterCollectionBounds(Collection<?> collection, int maxAllowed, String filterName) {
        if (collection != null && collection.size() > maxAllowed) {
            throw new BadRequestException(String.format(
                    "Number of selected %s (%d) exceeds maximum allowed limit of %d", filterName, collection.size(), maxAllowed));
        }
    }

    /**
     * Validates and resolves sort field string into RecommendationSortField enum.
     */
    public RecommendationSortField validateAndResolveSortField(String rawSort) {
        if (rawSort == null || rawSort.isBlank()) {
            return RecommendationSortField.RELEVANCE;
        }

        String normalized = rawSort.trim().toLowerCase();
        if (SORT_ALIASES.containsKey(normalized)) {
            return SORT_ALIASES.get(normalized);
        }

        try {
            return RecommendationSortField.valueOf(rawSort.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unsupported sort field: " + rawSort);
        }
    }

    /**
     * Resolves sort direction with fallback to DESC.
     */
    public Sort.Direction resolveSortDirection(String sortDirection) {
        if (sortDirection != null && "ASC".equalsIgnoreCase(sortDirection.trim())) {
            return Sort.Direction.ASC;
        }
        return Sort.Direction.DESC;
    }

    /**
     * Validates candidate discovery or custom sort field against an explicit allowlist.
     */
    public String validateSortField(String sortBy, List<String> allowlist) {
        if (sortBy == null || sortBy.isBlank()) {
            return allowlist.isEmpty() ? "COMPATIBILITY" : allowlist.get(0);
        }
        String upper = sortBy.trim().toUpperCase();
        for (String allowed : allowlist) {
            if (allowed.equalsIgnoreCase(upper)) {
                return allowed;
            }
        }
        throw new BadRequestException("Unsupported sort option: " + sortBy + ". Supported: " + allowlist);
    }

    /**
     * Creates a bounded, validated Pageable instance with deterministic tie-breaker (id DESC).
     */
    public Pageable buildBoundedPageable(int page, int size, RecommendationSortField sortField, Sort.Direction direction) {
        int validatedPage = Math.max(DEFAULT_PAGE, page);
        int validatedSize = (size <= 0) ? DEFAULT_SIZE : Math.min(size, MAX_PAGE_SIZE);

        Sort.Direction effectiveDirection = (direction != null) ? direction : Sort.Direction.DESC;
        RecommendationSortField effectiveSort = (sortField != null) ? sortField : RecommendationSortField.RELEVANCE;

        Sort sort = switch (effectiveSort) {
            case RECENT -> Sort.by(effectiveDirection, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));
            case MATCH_SCORE -> Sort.by(effectiveDirection, "matchScore").and(Sort.by(Sort.Direction.DESC, "id"));
            case SALARY_DESC -> Sort.by(Sort.Direction.DESC, "salary").and(Sort.by(Sort.Direction.DESC, "id"));
            case SALARY_ASC -> Sort.by(Sort.Direction.ASC, "salary").and(Sort.by(Sort.Direction.DESC, "id"));
            case EXPERIENCE -> Sort.by(effectiveDirection, "experience").and(Sort.by(Sort.Direction.DESC, "id"));
            case COMPANY -> Sort.by(effectiveDirection, "company").and(Sort.by(Sort.Direction.DESC, "id"));
            case TITLE -> Sort.by(effectiveDirection, "title").and(Sort.by(Sort.Direction.DESC, "id"));
            case RELEVANCE -> Sort.by(Sort.Direction.DESC, "id");
        };

        return PageRequest.of(validatedPage, validatedSize, sort);
    }

    public Pageable createBoundedPageable(int page, int size, RecommendationSortField sortField, String sortDirection) {
        return buildBoundedPageable(page, size, sortField, resolveSortDirection(sortDirection));
    }
}
