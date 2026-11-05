package com.hyrrapp.billing.repository;

import com.hyrrapp.billing.entity.BillingOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BillingOutboxEventRepository extends JpaRepository<BillingOutboxEvent, Long> {

    Optional<BillingOutboxEvent> findByEventId(String eventId);

    List<BillingOutboxEvent> findByStatusOrderByCreatedAtAsc(BillingOutboxEvent.Status status);
}

