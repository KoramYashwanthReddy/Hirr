package com.hyrrapp.modules.support.email.persistence.repository;

import com.hyrrapp.modules.support.email.persistence.entity.SupportInboundEmailEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupportInboundEmailEventRepository extends JpaRepository<SupportInboundEmailEventEntity, Long> {
    boolean existsByMessageId(String messageId);
    boolean existsByProviderEventId(String providerEventId);
    Optional<SupportInboundEmailEventEntity> findByMessageIdIgnoreCase(String messageId);
    List<SupportInboundEmailEventEntity> findTop100ByTicketReferenceIgnoreCaseAndProcessingStatusOrderByReceivedAtAscIdAsc(
            String ticketReference, String processingStatus);
}
