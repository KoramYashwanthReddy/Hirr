package com.hyrrapp.modules.referral.notification.repository;

import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.referral.notification.entity.ReferralNotificationLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralNotificationLogRepository extends JpaRepository<ReferralNotificationLogEntity, Long> {

    Optional<ReferralNotificationLogEntity> findByIdempotencyKey(String idempotencyKey);

    Page<ReferralNotificationLogEntity> findByRecipientUserId(Long recipientUserId, Pageable pageable);

    List<ReferralNotificationLogEntity> findByEventId(String eventId);

    Page<ReferralNotificationLogEntity> findByTenantId(String tenantId, Pageable pageable);

    @Query("SELECT r FROM ReferralNotificationLogEntity r WHERE " +
           "(:tenantId IS NULL OR r.tenantId = :tenantId) AND " +
           "(:eventId IS NULL OR r.eventId = :eventId) AND " +
           "(:notificationType IS NULL OR r.notificationType = :notificationType)")
    Page<ReferralNotificationLogEntity> searchLogs(
            @Param("tenantId") String tenantId,
            @Param("eventId") String eventId,
            @Param("notificationType") NotificationType notificationType,
            Pageable pageable);
}

