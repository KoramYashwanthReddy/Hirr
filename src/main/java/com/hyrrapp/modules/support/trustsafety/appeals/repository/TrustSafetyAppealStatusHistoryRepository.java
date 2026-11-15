package com.hyrrapp.modules.support.trustsafety.appeals.repository;

import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyAppealStatusHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyAppealStatusHistoryRepository extends JpaRepository<TrustSafetyAppealStatusHistoryEntity, Long> {

    List<TrustSafetyAppealStatusHistoryEntity> findByAppealIdOrderByRecordedAtAsc(Long appealId);

    List<TrustSafetyAppealStatusHistoryEntity> findByAppealReferenceOrderByRecordedAtAsc(String appealReference);
}

