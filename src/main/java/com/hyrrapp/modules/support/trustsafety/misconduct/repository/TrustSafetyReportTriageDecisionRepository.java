package com.hyrrapp.modules.support.trustsafety.misconduct.repository;

import com.hyrrapp.modules.support.trustsafety.misconduct.entity.TrustSafetyReportTriageDecisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyReportTriageDecisionRepository extends JpaRepository<TrustSafetyReportTriageDecisionEntity, Long> {

    List<TrustSafetyReportTriageDecisionEntity> findByReportIdOrderByCreatedAtDesc(Long reportId);

    List<TrustSafetyReportTriageDecisionEntity> findByReportReferenceOrderByCreatedAtDesc(String reportReference);
}

