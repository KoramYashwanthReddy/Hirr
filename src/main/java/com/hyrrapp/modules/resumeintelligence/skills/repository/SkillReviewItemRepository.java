package com.hyrrapp.modules.resumeintelligence.skills.repository;

import com.hyrrapp.modules.resumeintelligence.skills.entity.SkillReviewItemEntity;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewStatus;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SkillReviewItemRepository extends JpaRepository<SkillReviewItemEntity, Long> {

    List<SkillReviewItemEntity> findByStatus(SkillReviewStatus status);

    Page<SkillReviewItemEntity> findByStatus(SkillReviewStatus status, Pageable pageable);

    Page<SkillReviewItemEntity> findByReviewTypeAndStatus(SkillReviewType reviewType, SkillReviewStatus status, Pageable pageable);

    Optional<SkillReviewItemEntity> findByNormalizedTermAndStatus(String normalizedTerm, SkillReviewStatus status);

    boolean existsByNormalizedTermAndStatus(String normalizedTerm, SkillReviewStatus status);

    @Query("SELECT r FROM SkillReviewItemEntity r WHERE (:status IS NULL OR r.status = :status) AND (:type IS NULL OR r.reviewType = :type) ORDER BY r.createdAt DESC")
    Page<SkillReviewItemEntity> searchReviewItems(
            @Param("status") SkillReviewStatus status,
            @Param("type") SkillReviewType type,
            Pageable pageable
    );
}

