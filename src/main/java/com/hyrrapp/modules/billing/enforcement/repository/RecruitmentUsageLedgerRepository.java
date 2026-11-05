package com.hyrrapp.modules.billing.enforcement.repository;

import com.hyrrapp.modules.billing.enforcement.entity.RecruitmentUsageLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecruitmentUsageLedgerRepository extends JpaRepository<RecruitmentUsageLedgerEntity, Long> {

    List<RecruitmentUsageLedgerEntity> findByCompanyIdAndFeatureKeyOrderByCreatedAtDesc(Long companyId, String featureKey);

    List<RecruitmentUsageLedgerEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<RecruitmentUsageLedgerEntity> findByPeriodId(Long periodId);
}

