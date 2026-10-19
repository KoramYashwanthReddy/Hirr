package com.hyrrapp.modules.automation.repository;

import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ConsumerInboxRepository extends JpaRepository<ConsumerInboxEntity, Long> {

    boolean existsByEventIdAndConsumerName(String eventId, String consumerName);

    Optional<ConsumerInboxEntity> findByEventIdAndConsumerName(String eventId, String consumerName);

    long countByConsumerName(String consumerName);

    long countByTenantId(String tenantId);
}
