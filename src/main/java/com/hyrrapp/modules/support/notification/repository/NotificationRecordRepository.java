package com.hyrrapp.modules.support.notification.repository;

import com.hyrrapp.modules.support.notification.entity.NotificationRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository("supportNotificationRecordRepository")
public interface NotificationRecordRepository extends JpaRepository<NotificationRecordEntity, String> {

    Page<NotificationRecordEntity> findByRecipientIdOrderByCreatedAtDesc(Long recipientId, Pageable pageable);

    Page<NotificationRecordEntity> findByRecipientIdAndIsReadOrderByCreatedAtDesc(Long recipientId, Boolean isRead, Pageable pageable);

    long countByRecipientIdAndIsReadFalse(Long recipientId);

    @Modifying
    @Query("UPDATE NotificationRecordEntity r SET r.isRead = true, r.readAt = :now WHERE r.recipientId = :recipientId AND r.isRead = false")
    int markAllAsReadForUser(@Param("recipientId") Long recipientId, @Param("now") Instant now);

    List<NotificationRecordEntity> findTop100ByOrderByCreatedAtDesc();

    List<NotificationRecordEntity> findByCorrelationId(String correlationId);
}

