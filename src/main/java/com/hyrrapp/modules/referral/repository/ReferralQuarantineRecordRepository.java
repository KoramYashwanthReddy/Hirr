package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralQuarantineRecordEntity;
import com.hyrrapp.modules.referral.model.ReferralDefectCategory;
import com.hyrrapp.modules.referral.model.ReferralRemediationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralQuarantineRecordRepository extends JpaRepository<ReferralQuarantineRecordEntity, Long> {

    Optional<ReferralQuarantineRecordEntity> findByQuarantineUuid(String quarantineUuid);

    Page<ReferralQuarantineRecordEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<ReferralQuarantineRecordEntity> findByCompanyIdAndRemediationStatus(
            Long companyId, ReferralRemediationStatus status, Pageable pageable);

    Page<ReferralQuarantineRecordEntity> findByRemediationStatus(
            ReferralRemediationStatus status, Pageable pageable);

    List<ReferralQuarantineRecordEntity> findByRemediationStatus(ReferralRemediationStatus status);

    List<ReferralQuarantineRecordEntity> findByEntityTypeAndRecordId(String entityType, Long recordId);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndRemediationStatus(Long companyId, ReferralRemediationStatus status);

    long countByRemediationStatus(ReferralRemediationStatus status);

    long countByDefectCategory(ReferralDefectCategory defectCategory);
}

