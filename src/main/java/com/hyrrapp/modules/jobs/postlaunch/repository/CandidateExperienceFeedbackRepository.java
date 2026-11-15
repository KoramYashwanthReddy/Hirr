package com.hyrrapp.modules.jobs.postlaunch.repository;

import com.hyrrapp.modules.jobs.postlaunch.entity.CandidateExperienceFeedbackEntity;
import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackCategory;
import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CandidateExperienceFeedbackRepository extends JpaRepository<CandidateExperienceFeedbackEntity, Long> {

    List<CandidateExperienceFeedbackEntity> findByUserIdOrderByCreatedAtDesc(Long userId);

    Page<CandidateExperienceFeedbackEntity> findByReviewStatus(FeedbackReviewStatus reviewStatus, Pageable pageable);

    Page<CandidateExperienceFeedbackEntity> findByCategory(FeedbackCategory category, Pageable pageable);

    long countByReviewStatus(FeedbackReviewStatus reviewStatus);

    long countByCategory(FeedbackCategory category);

    @Query("SELECT AVG(f.rating) FROM CandidateExperienceFeedbackEntity f WHERE f.createdAt >= :since")
    Double calculateAverageRatingSince(@Param("since") LocalDateTime since);

    @Query("SELECT COUNT(f) FROM CandidateExperienceFeedbackEntity f WHERE f.rating <= 2 AND f.createdAt >= :since")
    long countNegativeFeedbackSince(@Param("since") LocalDateTime since);
}

