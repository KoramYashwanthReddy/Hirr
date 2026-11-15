package com.hyrrapp.common.orchestration.repository;

import com.hyrrapp.common.orchestration.entity.SupportEnvironmentPromotionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportEnvironmentPromotionRepository extends JpaRepository<SupportEnvironmentPromotionEntity, Long> {
    Optional<SupportEnvironmentPromotionEntity> findByPromotionId(String promotionId);
    boolean existsByPromotionId(String promotionId);
    List<SupportEnvironmentPromotionEntity> findByTargetEnvironmentOrderByCreatedAtDesc(String targetEnvironment);
    List<SupportEnvironmentPromotionEntity> findTop50ByOrderByCreatedAtDesc();
    boolean existsByTargetEnvironmentAndStatusIn(String targetEnvironment, List<String> statuses);
    Optional<SupportEnvironmentPromotionEntity> findFirstByTargetEnvironmentAndStatusOrderByCompletedAtDesc(String targetEnvironment, String status);
}

