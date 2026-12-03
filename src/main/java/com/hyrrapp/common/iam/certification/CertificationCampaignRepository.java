package com.hyrrapp.common.iam.certification;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.hyrrapp.common.iam.certification.CertificationModels.CampaignStatus;

public interface CertificationCampaignRepository extends JpaRepository<CertificationCampaignEntity, Long> {
    Optional<CertificationCampaignEntity> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CertificationCampaignEntity c where c.id = :id")
    Optional<CertificationCampaignEntity> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CertificationCampaignEntity c where c.status = :status and c.dueAt <= :now order by c.dueAt asc, c.id asc")
    List<CertificationCampaignEntity> findDueOverdue(@Param("status") CampaignStatus status, @Param("now") Instant now, Pageable pageable);

    @Query("""
            select c from CertificationCampaignEntity c
            where (:tenantId is null or c.tenantId = :tenantId)
              and (:status is null or c.status = :status)
            order by c.createdAt desc, c.id desc
            """)
    Page<CertificationCampaignEntity> findFiltered(@Param("tenantId") Long tenantId, @Param("status") CampaignStatus status, Pageable pageable);

    long countByStatus(CampaignStatus status);
    long countByTenantIdAndStatus(Long tenantId, CampaignStatus status);
}
