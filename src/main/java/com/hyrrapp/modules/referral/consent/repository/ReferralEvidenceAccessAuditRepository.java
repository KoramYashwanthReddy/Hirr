package com.hyrrapp.modules.referral.consent.repository;

import com.hyrrapp.modules.referral.consent.entity.ReferralEvidenceAccessAuditEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralEvidenceAccessAuditRepository extends JpaRepository<ReferralEvidenceAccessAuditEntity, Long> {

    List<ReferralEvidenceAccessAuditEntity> findByEvidenceIdOrderByAccessedAtDesc(Long evidenceId);

    Page<ReferralEvidenceAccessAuditEntity> findByCompanyIdOrderByAccessedAtDesc(Long companyId, Pageable pageable);

    List<ReferralEvidenceAccessAuditEntity> findByActorUserIdOrderByAccessedAtDesc(Long actorUserId);
}

