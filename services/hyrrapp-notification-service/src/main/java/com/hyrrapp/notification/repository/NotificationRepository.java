package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByUserId(Long userId, Pageable pageable);

    Page<Notification> findByUserIdAndStatus(Long userId, NotificationStatus status, Pageable pageable);

    long countByUserIdAndStatus(Long userId, NotificationStatus status);

    Optional<Notification> findByIdAndUserId(Long id, Long userId);

    Optional<Notification> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdAndUserId(Long id, Long userId);

    void deleteByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("UPDATE Notification n SET n.status = com.hyrrapp.notification.entity.NotificationStatus.READ, n.readAt = :now, n.updatedAt = :now WHERE n.userId = :userId AND n.status = com.hyrrapp.notification.entity.NotificationStatus.UNREAD")
    int markAllAsReadByUserId(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
