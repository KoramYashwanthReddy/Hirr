package com.hyrrapp.modules.recommendation.criteria;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.recommendation.enums.RecommendationSortField;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 30: Recommendation Search, Filtering, Sorting & Pagination Validator Tests")
class RecommendationSearchFilterValidatorTest {

    private RecommendationSearchFilterValidator validator;

    @BeforeEach
    void setUp() {
        validator = new RecommendationSearchFilterValidator();
    }

    @Nested
    @DisplayName("Search Query Normalization & Sanitization")
    class SearchQueryTests {

        @Test
        @DisplayName("Should return null for null or blank input")
        void shouldHandleNullAndBlank() {
            assertThat(validator.sanitizeSearchQuery(null)).isNull();
            assertThat(validator.sanitizeSearchQuery("")).isNull();
            assertThat(validator.sanitizeSearchQuery("   ")).isNull();
        }

        @Test
        @DisplayName("Should trim and clean input")
        void shouldTrimAndClean() {
            assertThat(validator.sanitizeSearchQuery("  Java Engineer  ")).isEqualTo("Java Engineer");
        }

        @Test
        @DisplayName("Should strip harmful script tags and dangerous HTML characters")
        void shouldStripHtmlAndScripts() {
            String sanitized = validator.sanitizeSearchQuery("<script>alert('xss')</script> Backend");
            assertThat(sanitized).doesNotContain("<script>").doesNotContain("</script>");
            assertThat(sanitized).contains("Backend");
        }

        @Test
        @DisplayName("Should truncate search strings that exceed maximum bound (100 characters)")
        void shouldTruncateExcessiveLength() {
            String longQuery = "a".repeat(150);
            String sanitized = validator.sanitizeSearchQuery(longQuery);
            assertThat(sanitized).hasSize(100);
        }
    }

    @Nested
    @DisplayName("Salary Range Validation")
    class SalaryRangeTests {

        @Test
        @DisplayName("Should pass for valid ranges and null bounds")
        void shouldPassValidRanges() {
            validator.validateSalaryRange(null, null);
            validator.validateSalaryRange(BigDecimal.valueOf(50000), null);
            validator.validateSalaryRange(null, BigDecimal.valueOf(150000));
            validator.validateSalaryRange(BigDecimal.valueOf(50000), BigDecimal.valueOf(150000));
            validator.validateSalaryRange(BigDecimal.valueOf(100000), BigDecimal.valueOf(100000));
        }

        @Test
        @DisplayName("Should reject negative minimum salary")
        void shouldRejectNegativeMin() {
            assertThatThrownBy(() -> validator.validateSalaryRange(BigDecimal.valueOf(-100), null))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Minimum salary cannot be negative");
        }

        @Test
        @DisplayName("Should reject negative maximum salary")
        void shouldRejectNegativeMax() {
            assertThatThrownBy(() -> validator.validateSalaryRange(null, BigDecimal.valueOf(-500)))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Maximum salary cannot be negative");
        }

        @Test
        @DisplayName("Should reject when minimum exceeds maximum")
        void shouldRejectMinGreaterThanMax() {
            assertThatThrownBy(() -> validator.validateSalaryRange(BigDecimal.valueOf(120000), BigDecimal.valueOf(90000)))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Minimum salary cannot exceed maximum salary");
        }
    }

    @Nested
    @DisplayName("Candidate Experience Range Validation")
    class ExperienceRangeTests {

        @Test
        @DisplayName("Should pass valid experience ranges")
        void shouldPassValidExperience() {
            validator.validateCandidateExperienceRange(null, null);
            validator.validateCandidateExperienceRange(2.0, 5.0);
            validator.validateCandidateExperienceRange(0.0, 10.0);
            validator.validateCandidateExperienceRange(5.0, 5.0);
        }

        @Test
        @DisplayName("Should reject negative minimum experience")
        void shouldRejectNegativeMin() {
            assertThatThrownBy(() -> validator.validateCandidateExperienceRange(-1.0, 5.0))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Minimum experience cannot be negative");
        }

        @Test
        @DisplayName("Should reject negative maximum experience")
        void shouldRejectNegativeMax() {
            assertThatThrownBy(() -> validator.validateCandidateExperienceRange(null, -2.0))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Maximum experience cannot be negative");
        }

        @Test
        @DisplayName("Should reject when minimum experience exceeds maximum")
        void shouldRejectMinGreaterThanMax() {
            assertThatThrownBy(() -> validator.validateCandidateExperienceRange(8.0, 3.0))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Minimum experience cannot exceed maximum experience");
        }
    }

    @Nested
    @DisplayName("Match Score Threshold Validation")
    class MatchScoreTests {

        @Test
        @DisplayName("Should pass scores within 0 to 100 or null")
        void shouldPassValidScores() {
            validator.validateMatchScore(null);
            validator.validateMatchScore(0);
            validator.validateMatchScore(50);
            validator.validateMatchScore(100);
        }

        @Test
        @DisplayName("Should reject negative match score")
        void shouldRejectNegativeScore() {
            assertThatThrownBy(() -> validator.validateMatchScore(-5))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Match score threshold must be between 0 and 100");
        }

        @Test
        @DisplayName("Should reject match score above 100")
        void shouldRejectScoreAbove100() {
            assertThatThrownBy(() -> validator.validateMatchScore(105))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Match score threshold must be between 0 and 100");
        }
    }

    @Nested
    @DisplayName("Sort Field Validation & Resolution")
    class SortFieldTests {

        @Test
        @DisplayName("Should default to RELEVANCE for null or blank sort")
        void shouldDefaultToRelevance() {
            assertThat(validator.validateAndResolveSortField(null)).isEqualTo(RecommendationSortField.RELEVANCE);
            assertThat(validator.validateAndResolveSortField("")).isEqualTo(RecommendationSortField.RELEVANCE);
            assertThat(validator.validateAndResolveSortField("   ")).isEqualTo(RecommendationSortField.RELEVANCE);
        }

        @Test
        @DisplayName("Should resolve exact enum names case-insensitively")
        void shouldResolveEnumNames() {
            assertThat(validator.validateAndResolveSortField("recent")).isEqualTo(RecommendationSortField.RECENT);
            assertThat(validator.validateAndResolveSortField("MATCH_SCORE")).isEqualTo(RecommendationSortField.MATCH_SCORE);
            assertThat(validator.validateAndResolveSortField("company")).isEqualTo(RecommendationSortField.COMPANY);
            assertThat(validator.validateAndResolveSortField("title")).isEqualTo(RecommendationSortField.TITLE);
            assertThat(validator.validateAndResolveSortField("experience")).isEqualTo(RecommendationSortField.EXPERIENCE);
        }

        @Test
        @DisplayName("Should resolve aliases like score, newest, and salary")
        void shouldResolveAliases() {
            assertThat(validator.validateAndResolveSortField("score")).isEqualTo(RecommendationSortField.MATCH_SCORE);
            assertThat(validator.validateAndResolveSortField("compatibility")).isEqualTo(RecommendationSortField.MATCH_SCORE);
            assertThat(validator.validateAndResolveSortField("newest")).isEqualTo(RecommendationSortField.RECENT);
            assertThat(validator.validateAndResolveSortField("created_at")).isEqualTo(RecommendationSortField.RECENT);
            assertThat(validator.validateAndResolveSortField("salary")).isEqualTo(RecommendationSortField.SALARY_DESC);
        }

        @Test
        @DisplayName("Should reject unsupported or malicious sort fields")
        void shouldRejectInvalidSortFields() {
            assertThatThrownBy(() -> validator.validateAndResolveSortField("password; DROP TABLE users;--"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Unsupported sort field");

            assertThatThrownBy(() -> validator.validateAndResolveSortField("random_column"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Unsupported sort field");
        }

        @Test
        @DisplayName("Should validate against explicit custom allowlist")
        void shouldValidateExplicitAllowlist() {
            List<String> allowlist = List.of("COMPATIBILITY", "EXPERIENCE", "NAME");
            assertThat(validator.validateSortField("COMPATIBILITY", allowlist)).isEqualTo("COMPATIBILITY");
            assertThat(validator.validateSortField("experience", allowlist)).isEqualTo("EXPERIENCE");

            assertThatThrownBy(() -> validator.validateSortField("UNKNOWN", allowlist))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Unsupported sort option");
        }
    }

    @Nested
    @DisplayName("Pagination Bounding & Deterministic Tie-Breaker")
    class PaginationTests {

        @Test
        @DisplayName("Should clamp page numbers and enforce max page size 50")
        void shouldClampPageAndSize() {
            Pageable p1 = validator.buildBoundedPageable(-5, 0, RecommendationSortField.RELEVANCE, Sort.Direction.DESC);
            assertThat(p1.getPageNumber()).isEqualTo(0);
            assertThat(p1.getPageSize()).isEqualTo(20); // Default fallback

            Pageable p2 = validator.buildBoundedPageable(2, 500, RecommendationSortField.RELEVANCE, Sort.Direction.DESC);
            assertThat(p2.getPageNumber()).isEqualTo(2);
            assertThat(p2.getPageSize()).isEqualTo(50); // Clamped max
        }

        @Test
        @DisplayName("Should append deterministic tie-breaker (id DESC) to Pageable Sort")
        void shouldAppendDeterministicTieBreaker() {
            Pageable pageable = validator.buildBoundedPageable(0, 10, RecommendationSortField.SALARY_DESC, Sort.Direction.DESC);
            Sort sort = pageable.getSort();
            assertThat(sort).isNotNull();

            // Tie breaker check: last order should be id DESC
            Sort.Order lastOrder = sort.toList().get(sort.toList().size() - 1);
            assertThat(lastOrder.getProperty()).isEqualTo("id");
            assertThat(lastOrder.getDirection()).isEqualTo(Sort.Direction.DESC);
        }
    }
}
