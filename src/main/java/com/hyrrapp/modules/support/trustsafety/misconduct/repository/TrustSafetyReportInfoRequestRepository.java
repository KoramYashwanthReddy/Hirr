package com.hyrrapp.modules.support.trustsafety.misconduct.repository;

import com.hyrrapp.modules.support.trustsafety.misconduct.entity.TrustSafetyReportInfoRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyReportInfoRequestRepository extends JpaRepository<TrustSafetyReportInfoRequestEntity, Long> {

    List<TrustSafetyReportInfoRequestEntity> findByReportIdOrderByCreatedAtAsc(Long reportId);

    List<TrustSafetyReportInfoRequestEntity> findByReportReferenceOrderByCreatedAtAsc(String reportReference);

    List<TrustSafetyReportInfoRequestEntity> findByReportIdAndIsRespondedFalse(Long reportId);
}

