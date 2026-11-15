package com.hyrrapp.common.processing.repository;

import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProcessingOutboxEventRepository extends JpaRepository<ProcessingOutboxEventEntity, Long> {

    Optional<ProcessingOutboxEventEntity> findByEventId(String eventId);

    List<ProcessingOutboxEventEntity> findByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
            String status, Instant threshold, Pageable pageable);

    List<ProcessingOutboxEventEntity> findAllByOrderByCreatedAtDesc();

    long countByStatus(String status);
}

