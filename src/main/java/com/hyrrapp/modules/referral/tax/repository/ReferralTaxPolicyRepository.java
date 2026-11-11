package com.hyrrapp.modules.referral.tax.repository;

import com.hyrrapp.modules.referral.tax.entity.ReferralTaxPolicyEntity;
import com.hyrrapp.modules.referral.tax.enums.TaxPolicyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralTaxPolicyRepository extends JpaRepository<ReferralTaxPolicyEntity, Long> {

    Optional<ReferralTaxPolicyEntity> findByCompanyIdAndPolicyCode(Long companyId, String policyCode);

    Page<ReferralTaxPolicyEntity> findByCompanyId(Long companyId, Pageable pageable);

    List<ReferralTaxPolicyEntity> findByCompanyId(Long companyId);

    List<ReferralTaxPolicyEntity> findByCompanyIdIsNull();

    @Query("""
        SELECT p FROM ReferralTaxPolicyEntity p
        WHERE (p.companyId = :companyId OR p.companyId IS NULL)
          AND p.status = :status
          AND p.jurisdiction = :jurisdiction
          AND p.effectiveFrom <= :evalDate
          AND (p.effectiveUntil IS NULL OR p.effectiveUntil >= :evalDate)
        ORDER BY (CASE WHEN p.companyId IS NOT NULL THEN 1 ELSE 0 END) DESC, p.id DESC
    """)
    List<ReferralTaxPolicyEntity> findApplicableActivePolicies(
            @Param("companyId") Long companyId,
            @Param("status") TaxPolicyStatus status,
            @Param("jurisdiction") String jurisdiction,
            @Param("evalDate") LocalDateTime evalDate
    );
}
