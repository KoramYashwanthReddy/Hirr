package com.hyrrapp.common.privacy.repository;

import com.hyrrapp.common.privacy.entity.PrivacyDeletionPlanEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PrivacyDeletionPlanRepository extends JpaRepository<PrivacyDeletionPlanEntity, Long> {
    Optional<PrivacyDeletionPlanEntity> findByPlanId(String planId);
    List<PrivacyDeletionPlanEntity> findByTargetSubjectIdentifier(String targetSubjectIdentifier);
    List<PrivacyDeletionPlanEntity> findByStatus(String status);
    List<PrivacyDeletionPlanEntity> findByOrderByCreatedAtDesc();
    boolean existsByPlanId(String planId);
}

