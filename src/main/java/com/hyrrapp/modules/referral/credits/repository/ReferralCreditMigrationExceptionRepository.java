package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.ReferralCreditMigrationExceptionEntity;
import com.hyrrapp.modules.referral.credits.enums.MigrationExceptionResolutionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralCreditMigrationExceptionRepository extends JpaRepository<ReferralCreditMigrationExceptionEntity, Long> {

    Optional<ReferralCreditMigrationExceptionEntity> findByExceptionReference(String exceptionReference);

    List<ReferralCreditMigrationExceptionEntity> findByMigrationRunIdOrderByCreatedAtAsc(Long migrationRunId);

    List<ReferralCreditMigrationExceptionEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<ReferralCreditMigrationExceptionEntity> findByCompanyIdAndResolutionStatusOrderByCreatedAtDesc(
            Long companyId,
            MigrationExceptionResolutionStatus resolutionStatus
    );

    List<ReferralCreditMigrationExceptionEntity> findByResolutionStatusOrderByCreatedAtDesc(
            MigrationExceptionResolutionStatus resolutionStatus
    );
}

