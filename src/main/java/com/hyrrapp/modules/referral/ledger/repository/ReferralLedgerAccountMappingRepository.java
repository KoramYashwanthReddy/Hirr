package com.hyrrapp.modules.referral.ledger.repository;

import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAccountMappingEntity;
import com.hyrrapp.modules.referral.ledger.enums.MappingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralLedgerAccountMappingRepository extends JpaRepository<ReferralLedgerAccountMappingEntity, Long> {

    @Query("SELECT m FROM ReferralLedgerAccountMappingEntity m WHERE m.classificationCode = :code " +
            "AND (m.companyId = :companyId OR m.companyId IS NULL) " +
            "AND m.status = com.hyrrapp.modules.referral.ledger.enums.MappingStatus.ACTIVE " +
            "AND m.effectiveFrom <= :now " +
            "AND (m.effectiveUntil IS NULL OR m.effectiveUntil >= :now) " +
            "ORDER BY m.companyId DESC NULLS LAST, m.versionNumber DESC")
    List<ReferralLedgerAccountMappingEntity> findActiveEffectiveMappings(
            @Param("code") String classificationCode,
            @Param("companyId") Long companyId,
            @Param("now") LocalDateTime now
    );

    List<ReferralLedgerAccountMappingEntity> findByClassificationCodeOrderByVersionNumberDesc(String classificationCode);

    List<ReferralLedgerAccountMappingEntity> findByCompanyIdOrCompanyIdIsNullOrderByClassificationCodeAscVersionNumberDesc(Long companyId);

    @Query("SELECT MAX(m.versionNumber) FROM ReferralLedgerAccountMappingEntity m " +
            "WHERE m.classificationCode = :code AND " +
            "((:companyId IS NULL AND m.companyId IS NULL) OR m.companyId = :companyId)")
    Integer findMaxVersion(
            @Param("code") String classificationCode,
            @Param("companyId") Long companyId
    );
}

