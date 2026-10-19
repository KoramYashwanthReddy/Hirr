package com.hyrrapp.modules.recommendation.criteria;

import com.hyrrapp.modules.recommendation.enums.RecommendationSortField;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.HashSet;
import java.util.Set;

/**
 * Common, validated pagination and criteria bounds for all recommendation query endpoints.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationQueryCriteria {

    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 50;

    @Min(value = 0, message = "Page index must not be negative")
    @Builder.Default
    private int page = DEFAULT_PAGE;

    @Min(value = 1, message = "Page size must be at least 1")
    @Max(value = MAX_PAGE_SIZE, message = "Page size must not exceed 50")
    @Builder.Default
    private int size = DEFAULT_PAGE_SIZE;

    @Builder.Default
    private RecommendationSortField sort = RecommendationSortField.RELEVANCE;

    @Builder.Default
    private Sort.Direction direction = Sort.Direction.DESC;

    @Min(value = 0, message = "Minimum match score cannot be less than 0")
    @Max(value = 100, message = "Minimum match score cannot exceed 100")
    private Integer minMatchScore;

    @Builder.Default
    private Set<Long> excludedTargetIds = new HashSet<>();

    public int getClampedSize() {
        return Math.min(Math.max(1, this.size), MAX_PAGE_SIZE);
    }

    public Pageable toPageable() {
        Sort sortObj = switch (this.sort != null ? this.sort : RecommendationSortField.RELEVANCE) {
            case RECENT -> Sort.by(Sort.Direction.DESC, "createdAt");
            case MATCH_SCORE -> Sort.by(Sort.Direction.DESC, "matchScore");
            case SALARY_DESC -> Sort.by(Sort.Direction.DESC, "salary");
            case SALARY_ASC -> Sort.by(Sort.Direction.ASC, "salary");
            case EXPERIENCE -> Sort.by(Sort.Direction.DESC, "experience");
            case COMPANY -> Sort.by(Sort.Direction.ASC, "company");
            case TITLE -> Sort.by(Sort.Direction.ASC, "title");
            case RELEVANCE -> Sort.unsorted();
        };
        return PageRequest.of(Math.max(0, this.page), getClampedSize(), sortObj);
    }
}
