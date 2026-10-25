package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.NotificationEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationEventRepository extends JpaRepository<NotificationEvent, Long> {

    List<NotificationEvent> findByRecipientEmailOrderByCreatedAtDesc(String email);

    Page<NotificationEvent> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    List<NotificationEvent> findByStatus(NotificationEvent.Status status);
}
