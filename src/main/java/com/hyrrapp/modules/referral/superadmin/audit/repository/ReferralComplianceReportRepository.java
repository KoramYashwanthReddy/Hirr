package com.hyrrapp.modules.referral.superadmin.audit.repository;

import com.hyrrapp.modules.referral.superadmin.audit.entity.ReferralComplianceReportEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralComplianceReportRepository extends JpaRepository<ReferralComplianceReportEntity, Long> {

    Optional<ReferralComplianceReportEntity> findByReportReference(String reportReference);

    Page<ReferralComplianceReportEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<ReferralComplianceReportEntity> findByRequestingUserIdOrderByCreatedAtDesc(Long requestingUserId, Pageable pageable);

    Page<ReferralComplianceReportEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);
}

