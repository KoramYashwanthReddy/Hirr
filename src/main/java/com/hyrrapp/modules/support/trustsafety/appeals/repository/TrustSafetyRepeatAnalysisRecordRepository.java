package com.hyrrapp.modules.support.trustsafety.appeals.repository;

import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyRepeatAnalysisRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TrustSafetyRepeatAnalysisRecordRepository extends JpaRepository<TrustSafetyRepeatAnalysisRecordEntity, Long> {

    List<TrustSafetyRepeatAnalysisRecordEntity> findByTargetTypeAndTargetId(String targetType, Long targetId);

    Optional<TrustSafetyRepeatAnalysisRecordEntity> findTopByTargetTypeAndTargetIdOrderByAnalyzedAtDesc(String targetType, Long targetId);

    Page<TrustSafetyRepeatAnalysisRecordEntity> findByHumanReviewedFalse(Pageable pageable);

    Page<TrustSafetyRepeatAnalysisRecordEntity> findByTargetType(String targetType, Pageable pageable);
}

