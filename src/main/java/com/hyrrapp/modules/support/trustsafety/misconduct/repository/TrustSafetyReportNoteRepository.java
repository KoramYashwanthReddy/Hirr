package com.hyrrapp.modules.support.trustsafety.misconduct.repository;

import com.hyrrapp.modules.support.trustsafety.misconduct.entity.TrustSafetyReportNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyReportNoteRepository extends JpaRepository<TrustSafetyReportNoteEntity, Long> {

    List<TrustSafetyReportNoteEntity> findByReportIdOrderByCreatedAtAsc(Long reportId);

    List<TrustSafetyReportNoteEntity> findByReportReferenceOrderByCreatedAtAsc(String reportReference);
}

