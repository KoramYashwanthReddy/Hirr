package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.InboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InboxEventRepository extends JpaRepository<InboxEvent, Long> {

    Optional<InboxEvent> findByEventId(String eventId);

    boolean existsByEventId(String eventId);
}
