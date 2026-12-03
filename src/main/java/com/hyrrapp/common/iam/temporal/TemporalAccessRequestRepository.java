package com.hyrrapp.common.iam.temporal;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static com.hyrrapp.common.iam.temporal.TemporalAccessModels.*;

public interface TemporalAccessRequestRepository extends JpaRepository<TemporalAccessRequestEntity, Long> {

    Optional<TemporalAccessRequestEntity> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TemporalAccessRequestEntity t where t.id = :id")
    Optional<TemporalAccessRequestEntity> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TemporalAccessRequestEntity t where t.status = :status and t.effectiveFrom <= :now and t.expiresAt > :now order by t.effectiveFrom asc, t.id asc")
    List<TemporalAccessRequestEntity> findDueForActivation(@Param("status") TemporalStatus status,
                                                           @Param("now") Instant now,
                                                           Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TemporalAccessRequestEntity t where t.status in :statuses and t.expiresAt <= :now order by t.expiresAt asc, t.id asc")
    List<TemporalAccessRequestEntity> findDueForExpiration(@Param("statuses") Collection<TemporalStatus> statuses,
                                                           @Param("now") Instant now,
                                                           Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TemporalAccessRequestEntity t where t.status = :status and t.reminderSentAt is null and t.expiresAt > :now and t.expiresAt <= :threshold order by t.expiresAt asc, t.id asc")
    List<TemporalAccessRequestEntity> findDueForReminder(@Param("status") TemporalStatus status,
                                                         @Param("now") Instant now,
                                                         @Param("threshold") Instant threshold,
                                                         Pageable pageable);

    @Query("""
            select t from TemporalAccessRequestEntity t
            where (:tenantId is null or t.tenantId = :tenantId)
              and (:status is null or t.status = :status)
              and (:tier is null or t.accessTier = :tier)
              and (:principalId is null or t.principalId = :principalId)
            order by t.createdAt desc, t.id desc
            """)
    Page<TemporalAccessRequestEntity> findFiltered(@Param("tenantId") Long tenantId,
                                                   @Param("status") TemporalStatus status,
                                                   @Param("tier") AccessTier tier,
                                                   @Param("principalId") Long principalId,
                                                   Pageable pageable);

    long countByStatus(TemporalStatus status);

    long countByTenantIdAndStatus(Long tenantId, TemporalStatus status);

    List<TemporalAccessRequestEntity> findTop20ByStatusOrderByExpiresAtAscIdAsc(TemporalStatus status);

    List<TemporalAccessRequestEntity> findTop20ByTenantIdAndStatusOrderByExpiresAtAscIdAsc(Long tenantId, TemporalStatus status);
}
