package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.ReferralCreditMigrationRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralCreditMigrationRunRepository extends JpaRepository<ReferralCreditMigrationRunEntity, Long> {

    Optional<ReferralCreditMigrationRunEntity> findByRunReference(String runReference);

    Optional<ReferralCreditMigrationRunEntity> findByIdempotencyKey(String idempotencyKey);

    List<ReferralCreditMigrationRunEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<ReferralCreditMigrationRunEntity> findAllByOrderByCreatedAtDesc();
}

