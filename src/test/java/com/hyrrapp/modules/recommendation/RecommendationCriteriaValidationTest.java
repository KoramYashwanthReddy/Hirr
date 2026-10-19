package com.hyrrapp.modules.recommendation;

import com.hyrrapp.modules.recommendation.criteria.RecommendationQueryCriteria;
import com.hyrrapp.modules.recommendation.dto.request.CandidateRecommendationRequest;
import com.hyrrapp.modules.recommendation.dto.request.JobRecommendationRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationFeedbackRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.RecommendationSortField;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class RecommendationCriteriaValidationTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @Test
    @DisplayName("Should accept valid RecommendationQueryCriteria and clamp bounds correctly")
    void shouldAcceptValidCriteriaAndClamp() {
        RecommendationQueryCriteria criteria = RecommendationQueryCriteria.builder()
                .page(0)
                .size(25)
                .sort(RecommendationSortField.MATCH_SCORE)
                .minMatchScore(70)
                .build();

        Set<ConstraintViolation<RecommendationQueryCriteria>> violations = validator.validate(criteria);
        assertThat(violations).isEmpty();
        assertThat(criteria.getClampedSize()).isEqualTo(25);

        Pageable pageable = criteria.toPageable();
        assertThat(pageable.getPageNumber()).isEqualTo(0);
        assertThat(pageable.getPageSize()).isEqualTo(25);
    }

    @Test
    @DisplayName("Should clamp requested sizes exceeding MAX_PAGE_SIZE (50)")
    void shouldClampExcessivePageSize() {
        RecommendationQueryCriteria criteria = RecommendationQueryCriteria.builder()
                .page(1)
                .size(100)
                .build();

        // Bean validation will detect violation if size > 50
        Set<ConstraintViolation<RecommendationQueryCriteria>> violations = validator.validate(criteria);
        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getMessage()).contains("must not exceed 50");

        // getClampedSize ensures runtime safety even if unvalidated
        assertThat(criteria.getClampedSize()).isEqualTo(50);
        assertThat(criteria.toPageable().getPageSize()).isEqualTo(50);
    }

    @Test
    @DisplayName("Should reject negative page numbers and invalid score ranges")
    void shouldRejectNegativePageAndInvalidScore() {
        RecommendationQueryCriteria criteria = RecommendationQueryCriteria.builder()
                .page(-1)
                .size(10)
                .minMatchScore(150)
                .build();

        Set<ConstraintViolation<RecommendationQueryCriteria>> violations = validator.validate(criteria);
        assertThat(violations).hasSize(2);
    }

    @Test
    @DisplayName("Should validate RecommendationFeedbackRequest required fields and constraints")
    void shouldValidateFeedbackRequest() {
        // Missing category and negative targetId
        RecommendationFeedbackRequest invalid = RecommendationFeedbackRequest.builder()
                .category(null)
                .targetId(-5L)
                .feedbackType(FeedbackType.DISMISS)
                .reason("A".repeat(300)) // exceeds 250 max
                .build();

        Set<ConstraintViolation<RecommendationFeedbackRequest>> violations = validator.validate(invalid);
        assertThat(violations).hasSize(3);

        // Valid feedback
        RecommendationFeedbackRequest valid = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(101L)
                .feedbackType(FeedbackType.DISMISS)
                .reason("Not currently looking in this location")
                .build();

        Set<ConstraintViolation<RecommendationFeedbackRequest>> validViolations = validator.validate(valid);
        assertThat(validViolations).isEmpty();
    }

    @Test
    @DisplayName("Should validate RecommendationPreferencesDto discovery pace pattern")
    void shouldValidatePreferencesDto() {
        RecommendationPreferencesDto valid = RecommendationPreferencesDto.builder()
                .discoveryPace("STRICT")
                .minMatchScoreThreshold(80)
                .build();

        assertThat(validator.validate(valid)).isEmpty();

        RecommendationPreferencesDto invalid = RecommendationPreferencesDto.builder()
                .discoveryPace("AGGRESSIVE") // invalid pattern
                .minMatchScoreThreshold(40) // below 50 minimum
                .build();

        Set<ConstraintViolation<RecommendationPreferencesDto>> violations = validator.validate(invalid);
        assertThat(violations).hasSize(2);
    }

    @Test
    @DisplayName("Should validate JobRecommendationRequest salary boundaries")
    void shouldValidateJobRecommendationRequest() {
        JobRecommendationRequest invalid = JobRecommendationRequest.builder()
                .minSalary(new BigDecimal("-1000"))
                .build();

        Set<ConstraintViolation<JobRecommendationRequest>> violations = validator.validate(invalid);
        assertThat(violations).hasSize(1);
    }
}
