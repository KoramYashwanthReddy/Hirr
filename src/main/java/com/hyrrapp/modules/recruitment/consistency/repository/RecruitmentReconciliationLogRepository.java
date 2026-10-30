package com.hyrrapp.modules.recruitment.consistency.repository;

import com.hyrrapp.modules.recruitment.consistency.entity.RecruitmentReconciliationLog;
import com.hyrrapp.modules.recruitment.consistency.enums.ReconciliationStatus;
import com.hyrrapp.modules.recruitment.consistency.enums.ReconciliationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecruitmentReconciliationLogRepository extends JpaRepository<RecruitmentReconciliationLog, Long> {

    List<RecruitmentReconciliationLog> findByCompanyId(Long companyId);

    Page<RecruitmentReconciliationLog> findByCompanyIdAndStatus(Long companyId, ReconciliationStatus status, Pageable pageable);

    List<RecruitmentReconciliationLog> findByCompanyIdAndReconciliationType(Long companyId, ReconciliationType reconciliationType);

    Page<RecruitmentReconciliationLog> findByStatus(ReconciliationStatus status, Pageable pageable);

    long countByCompanyIdAndStatus(Long companyId, ReconciliationStatus status);

    long countByStatus(ReconciliationStatus status);
}

