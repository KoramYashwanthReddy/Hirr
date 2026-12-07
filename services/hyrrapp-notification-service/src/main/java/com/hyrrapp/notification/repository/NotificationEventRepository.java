package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.NotificationEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationEventRepository extends JpaRepository<NotificationEvent, Long> {

    @Query("""
            select n from NotificationEvent n
            where lower(n.recipientEmail) = lower(:email)
              and (n.userId = :userId or n.userId is null)
              and (n.tenantId is null or n.tenantId = :tenantId)
            """)
    List<NotificationEvent> findVisibleByRecipient(@Param("email") String email,
                                                   @Param("userId") Long userId,
                                                   @Param("tenantId") Long tenantId,
                                                   Pageable pageable);

    @Query("""
            select n from NotificationEvent n
            where n.id = :id
              and lower(n.recipientEmail) = lower(:email)
              and (n.userId = :userId or n.userId is null)
              and (n.tenantId is null or n.tenantId = :tenantId)
            """)
    Optional<NotificationEvent> findVisibleById(@Param("id") Long id,
                                                 @Param("email") String email,
                                                 @Param("userId") Long userId,
                                                 @Param("tenantId") Long tenantId);

    Page<NotificationEvent> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    List<NotificationEvent> findByStatus(NotificationEvent.Status status);
}
