package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralAuditFindingEntity;
import com.hyrrapp.modules.referral.model.ReferralFindingSeverity;
import com.hyrrapp.modules.referral.model.ReferralFindingStatus;
import com.hyrrapp.modules.referral.model.ReferralIntegrationCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralAuditFindingRepository extends JpaRepository<ReferralAuditFindingEntity, Long> {

    Optional<ReferralAuditFindingEntity> findByFindingCode(String findingCode);

    boolean existsByFindingCode(String findingCode);

    List<ReferralAuditFindingEntity> findByStatus(ReferralFindingStatus status);

    List<ReferralAuditFindingEntity> findBySeverity(ReferralFindingSeverity severity);

    List<ReferralAuditFindingEntity> findByCategory(ReferralIntegrationCategory category);

    List<ReferralAuditFindingEntity> findAllByOrderByCreatedAtDesc();

    long countByStatus(ReferralFindingStatus status);

    long countBySeverity(ReferralFindingSeverity severity);
}

