package com.hyrrapp.common.iam.certification;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static com.hyrrapp.common.iam.certification.CertificationModels.RemediationStatus;
import static com.hyrrapp.common.iam.certification.CertificationModels.ReviewDecision;

public interface CertificationItemRepository extends JpaRepository<CertificationItemEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from CertificationItemEntity i where i.id = :id")
    Optional<CertificationItemEntity> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select i from CertificationItemEntity i
            where i.campaignId = :campaignId
              and (:decision is null or i.decision = :decision)
            order by i.id asc
            """)
    Page<CertificationItemEntity> findByCampaign(@Param("campaignId") Long campaignId, @Param("decision") ReviewDecision decision, Pageable pageable);

    List<CertificationItemEntity> findByCampaignIdAndDecision(Long campaignId, ReviewDecision decision);

    long countByCampaignId(Long campaignId);
    long countByCampaignIdAndDecision(Long campaignId, ReviewDecision decision);
    long countByCampaignIdAndRemediationStatusIn(Long campaignId, Collection<RemediationStatus> statuses);
    long countByDecision(ReviewDecision decision);
    long countByTenantIdAndDecision(Long tenantId, ReviewDecision decision);
    long countByRemediationStatus(RemediationStatus status);
    long countByTenantIdAndRemediationStatus(Long tenantId, RemediationStatus status);
}
