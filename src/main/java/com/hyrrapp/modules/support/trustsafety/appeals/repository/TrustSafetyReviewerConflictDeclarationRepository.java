package com.hyrrapp.modules.support.trustsafety.appeals.repository;

import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyReviewerConflictDeclarationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyReviewerConflictDeclarationRepository extends JpaRepository<TrustSafetyReviewerConflictDeclarationEntity, Long> {

    List<TrustSafetyReviewerConflictDeclarationEntity> findByAppealId(Long appealId);

    List<TrustSafetyReviewerConflictDeclarationEntity> findByReviewerId(String reviewerId);
}

