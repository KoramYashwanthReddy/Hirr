package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.NotificationDigestItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Set;

@Repository
public interface NotificationDigestItemRepository extends JpaRepository<NotificationDigestItem, Long> {

    List<NotificationDigestItem> findByBatchId(Long batchId);

    boolean existsByNotificationId(Long notificationId);

    @Query("SELECT i.notificationId FROM NotificationDigestItem i WHERE i.notificationId IN :notificationIds")
    Set<Long> findAlreadyDigestedNotificationIds(@Param("notificationIds") Collection<Long> notificationIds);
}

