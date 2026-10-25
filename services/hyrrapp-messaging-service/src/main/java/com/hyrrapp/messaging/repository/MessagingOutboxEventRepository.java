package com.hyrrapp.messaging.repository;

import com.hyrrapp.messaging.entity.MessagingOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessagingOutboxEventRepository extends JpaRepository<MessagingOutboxEvent, Long> {

    List<MessagingOutboxEvent> findByPublishedFalseOrderByCreatedAtAsc();
}
