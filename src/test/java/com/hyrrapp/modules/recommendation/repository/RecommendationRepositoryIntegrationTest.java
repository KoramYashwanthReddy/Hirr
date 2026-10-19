package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.*;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 36: Recommendation Repository and Persistence Integration Tests")
class RecommendationRepositoryIntegrationTest {

    @Autowired
    private RecommendationFeedbackRepository feedbackRepository;

    @Autowired
    private UserSavedJobRepository savedJobRepository;

    @Autowired
    private UserRecommendationPreferenceRepository preferenceRepository;

    @Autowired
    private CandidateJobMatchRepository candidateJobMatchRepository;

    @Autowired
    private RecommendationImpressionRepository impressionRepository;

    @Autowired
    private RecommendationActivityRepository activityRepository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        feedbackRepository.deleteAll();
        savedJobRepository.deleteAll();
        preferenceRepository.deleteAll();
        candidateJobMatchRepository.deleteAll();
        impressionRepository.deleteAll();
        activityRepository.deleteAll();
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("1. RecommendationFeedback: persist, query by composite key, update lifecycle, and count")
    void testFeedbackPersistenceAndQuery() {
        RecommendationFeedback feedback = RecommendationFeedback.builder()
                .userId(101L)
                .category(RecommendationCategory.JOBS)
                .targetId(5001L)
                .feedbackType(FeedbackType.RELEVANT)
                .reason("Direct match on Java 21 and Spring Boot")
                .trackingId("trk-101-5001")
                .companyId(42L)
                .active(true)
                .build();

        RecommendationFeedback saved = feedbackRepository.save(feedback);
        entityManager.flush();
        entityManager.clear();

        assertThat(saved.getId()).isNotNull();

        Optional<RecommendationFeedback> retrieved = feedbackRepository.findByUserIdAndCategoryAndTargetId(
                101L, RecommendationCategory.JOBS, 5001L);
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getFeedbackType()).isEqualTo(FeedbackType.RELEVANT);
        assertThat(retrieved.get().getReason()).contains("Java 21");
        assertThat(retrieved.get().getCreatedAt()).isNotNull();
        assertThat(retrieved.get().getUpdatedAt()).isNotNull();

        // Check exists query
        boolean exists = feedbackRepository.existsByUserIdAndCategoryAndTargetIdAndFeedbackType(
                101L, RecommendationCategory.JOBS, 5001L, FeedbackType.RELEVANT);
        assertThat(exists).isTrue();

        // Update feedback to DISMISS
        RecommendationFeedback toUpdate = retrieved.get();
        toUpdate.setFeedbackType(FeedbackType.NOT_RELEVANT);
        toUpdate.setActive(false);
        toUpdate.setDismissedAt(LocalDateTime.now());
        feedbackRepository.save(toUpdate);
        entityManager.flush();
        entityManager.clear();

        Optional<RecommendationFeedback> updated = feedbackRepository.findById(saved.getId());
        assertThat(updated).isPresent();
        assertThat(updated.get().getFeedbackType()).isEqualTo(FeedbackType.NOT_RELEVANT);
        assertThat(updated.get().isActive()).isFalse();
        assertThat(updated.get().getDismissedAt()).isNotNull();
    }

    @Test
    @DisplayName("2. RecommendationFeedback: pagination and category filtering")
    void testFeedbackPaginationAndFiltering() {
        for (long i = 1; i <= 5; i++) {
            feedbackRepository.save(RecommendationFeedback.builder()
                    .userId(202L)
                    .category(RecommendationCategory.JOBS)
                    .targetId(6000L + i)
                    .feedbackType(FeedbackType.SAVE)
                    .active(true)
                    .build());
        }
        for (long i = 1; i <= 3; i++) {
            feedbackRepository.save(RecommendationFeedback.builder()
                    .userId(202L)
                    .category(RecommendationCategory.COMPANIES)
                    .targetId(7000L + i)
                    .feedbackType(FeedbackType.POSITIVE_FEEDBACK)
                    .active(true)
                    .build());
        }
        entityManager.flush();
        entityManager.clear();

        Page<RecommendationFeedback> jobFeedbacks = feedbackRepository.findByUserIdAndCategory(
                202L, RecommendationCategory.JOBS, PageRequest.of(0, 3, Sort.by("id").ascending()));
        assertThat(jobFeedbacks.getTotalElements()).isEqualTo(5);
        assertThat(jobFeedbacks.getContent()).hasSize(3);
        assertThat(jobFeedbacks.getTotalPages()).isEqualTo(2);

        Page<RecommendationFeedback> companyFeedbacks = feedbackRepository.findByUserIdAndCategory(
                202L, RecommendationCategory.COMPANIES, PageRequest.of(0, 10));
        assertThat(companyFeedbacks.getTotalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("3. UserSavedJob: bookmarking, unique constraint enforcement, and custom queries")
    void testUserSavedJobLifecycleAndUniqueConstraint() {
        UserSavedJob savedJob = UserSavedJob.builder()
                .userId(303L)
                .jobId(999L)
                .build();

        savedJobRepository.save(savedJob);
        entityManager.flush();

        assertThat(savedJobRepository.existsByUserIdAndJobId(303L, 999L)).isTrue();
        assertThat(savedJobRepository.findJobIdsByUserId(303L)).containsExactly(999L);

        // Attempt duplicate save -> DataIntegrityViolationException on unique constraint
        UserSavedJob duplicate = UserSavedJob.builder()
                .userId(303L)
                .jobId(999L)
                .build();

        assertThatThrownBy(() -> {
            savedJobRepository.save(duplicate);
            entityManager.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);

        entityManager.clear();

        // Delete bookmark
        savedJobRepository.deleteByUserIdAndJobId(303L, 999L);
        entityManager.flush();
        entityManager.clear();

        assertThat(savedJobRepository.existsByUserIdAndJobId(303L, 999L)).isFalse();
    }

    @Test
    @DisplayName("4. UserRecommendationPreference: persistence, defaults, and unique user constraint")
    void testUserRecommendationPreference() {
        UserRecommendationPreference pref = UserRecommendationPreference.builder()
                .userId(404L)
                .discoveryPace("EXPLORATORY")
                .minMatchScoreThreshold(80)
                .preferredJobTypes("FULL_TIME,REMOTE")
                .preferredLocations("San Francisco,London,Bangalore")
                .build();

        preferenceRepository.save(pref);
        entityManager.flush();
        entityManager.clear();

        Optional<UserRecommendationPreference> retrieved = preferenceRepository.findByUserId(404L);
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getDiscoveryPace()).isEqualTo("EXPLORATORY");
        assertThat(retrieved.get().getMinMatchScoreThreshold()).isEqualTo(80);
        assertThat(retrieved.get().getPreferredJobTypes()).isEqualTo("FULL_TIME,REMOTE");
        assertThat(retrieved.get().getVersion()).isNotNull();

        // Duplicate preference for same user should violate unique constraint
        UserRecommendationPreference duplicate = UserRecommendationPreference.builder()
                .userId(404L)
                .discoveryPace("FOCUSED")
                .build();

        assertThatThrownBy(() -> {
            preferenceRepository.save(duplicate);
            entityManager.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("5. CandidateJobMatch: compatibility score ranking pagination")
    void testCandidateJobMatchScoringAndRanking() {
        candidateJobMatchRepository.save(CandidateJobMatch.builder()
                .candidateId(501L)
                .jobId(10L)
                .compatibilityScore(new BigDecimal("92.50"))
                .compatibilityLevel("EXCELLENT")
                .matchedSkillsCount(5)
                .missingSkillsCount(0)
                .explanation("Perfect match on core skills")
                .build());

        candidateJobMatchRepository.save(CandidateJobMatch.builder()
                .candidateId(501L)
                .jobId(20L)
                .compatibilityScore(new BigDecimal("78.00"))
                .compatibilityLevel("STRONG")
                .matchedSkillsCount(4)
                .missingSkillsCount(1)
                .explanation("Missing secondary skill")
                .build());

        candidateJobMatchRepository.save(CandidateJobMatch.builder()
                .candidateId(501L)
                .jobId(30L)
                .compatibilityScore(new BigDecimal("61.20"))
                .compatibilityLevel("MODERATE")
                .matchedSkillsCount(2)
                .missingSkillsCount(3)
                .explanation("Partial match")
                .build());

        entityManager.flush();
        entityManager.clear();

        Page<CandidateJobMatch> topMatches = candidateJobMatchRepository
                .findByCandidateIdOrderByCompatibilityScoreDesc(501L, PageRequest.of(0, 10));

        assertThat(topMatches.getTotalElements()).isEqualTo(3);
        List<CandidateJobMatch> list = topMatches.getContent();
        assertThat(list.get(0).getCompatibilityScore()).isEqualByComparingTo("92.50");
        assertThat(list.get(1).getCompatibilityScore()).isEqualByComparingTo("78.00");
        assertThat(list.get(2).getCompatibilityScore()).isEqualByComparingTo("61.20");
    }

    @Test
    @DisplayName("6. RecommendationImpression: track impression events across placements")
    void testRecommendationImpressionPersistence() {
        RecommendationImpression impression = RecommendationImpression.builder()
                .userId(601L)
                .category(RecommendationCategory.JOBS)
                .targetId(100L)
                .trackingId("imp-trk-601-100")
                .sourcePlacement("HERO_DISCOVERY_CAROUSEL")
                .position(1)
                .dwellTimeMs(4500L)
                .build();

        RecommendationImpression saved = impressionRepository.save(impression);
        entityManager.flush();
        entityManager.clear();

        assertThat(saved.getId()).isNotNull();
        Optional<RecommendationImpression> found = impressionRepository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getSourcePlacement()).isEqualTo("HERO_DISCOVERY_CAROUSEL");
        assertThat(found.get().getTrackingId()).isEqualTo("imp-trk-601-100");
    }
}
