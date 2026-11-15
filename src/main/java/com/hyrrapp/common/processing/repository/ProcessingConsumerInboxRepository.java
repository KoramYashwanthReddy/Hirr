package com.hyrrapp.common.processing.repository;

import com.hyrrapp.common.processing.entity.ProcessingConsumerInboxEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProcessingConsumerInboxRepository extends JpaRepository<ProcessingConsumerInboxEntity, Long> {

    Optional<ProcessingConsumerInboxEntity> findByConsumerIdAndEventIdAndHandlerName(
            String consumerId, String eventId, String handlerName);

    List<ProcessingConsumerInboxEntity> findByTenantIdOrderByCreatedAtDesc(Long tenantId);

    List<ProcessingConsumerInboxEntity> findAllByOrderByCreatedAtDesc();
}

