package com.hyrrapp.jobs.outbox;

import com.hyrrapp.common.search.outbox.SearchOutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for managing search outbox records in hyrrapp-jobs-service.
 */
@Repository
public interface JobSearchOutboxEventRepository extends JpaRepository<JobSearchOutboxEvent, Long> {

    Optional<JobSearchOutboxEvent> findByEventId(String eventId);

    List<JobSearchOutboxEvent> findByStatusOrderByCreatedAtAsc(SearchOutboxStatus status);

    List<JobSearchOutboxEvent> findByTenantIdAndAggregateId(Long tenantId, Long aggregateId);
}

