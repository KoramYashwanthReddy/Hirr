package com.hyrrapp.modules.support.notification.repository;

import com.hyrrapp.modules.support.notification.entity.NotificationDeliveryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository("supportNotificationDeliveryRepository")
public interface NotificationDeliveryRepository extends JpaRepository<NotificationDeliveryEntity, String> {
    List<NotificationDeliveryEntity> findByNotificationRecordId(String notificationRecordId);
    Page<NotificationDeliveryEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
    List<NotificationDeliveryEntity> findByStatus(String status);
    long countByStatus(String status);
    long countByChannel(String channel);
}

