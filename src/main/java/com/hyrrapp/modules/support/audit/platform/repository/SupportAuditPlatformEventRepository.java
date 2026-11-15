package com.hyrrapp.modules.support.audit.platform.repository;

import com.hyrrapp.modules.support.audit.platform.entity.SupportAuditPlatformEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAuditPlatformEventRepository extends JpaRepository<SupportAuditPlatformEventEntity, Long>,
        JpaSpecificationExecutor<SupportAuditPlatformEventEntity> {

    Optional<SupportAuditPlatformEventEntity> findByEventId(String eventId);

    Optional<SupportAuditPlatformEventEntity> findFirstByChainPartitionKeyOrderByChainSequenceDesc(String partitionKey);

    List<SupportAuditPlatformEventEntity> findByChainPartitionKeyAndChainSequenceBetweenOrderByChainSequenceAsc(
            String partitionKey, Long startSequence, Long endSequence);

    List<SupportAuditPlatformEventEntity> findByCompanyScopeOrderByCreatedAtDesc(String companyScope);

    long countByEventCategory(String eventCategory);

    long countByOutcome(String outcome);

    long countByCreatedAtAfter(Instant after);

    long countByOutcomeAndCreatedAtAfter(String outcome, Instant after);

    List<SupportAuditPlatformEventEntity> findByActorEmailAndCreatedAtAfter(String actorEmail, Instant after);

    List<SupportAuditPlatformEventEntity> findByEventTypeInAndCreatedAtAfter(List<String> eventTypes, Instant after);
}

