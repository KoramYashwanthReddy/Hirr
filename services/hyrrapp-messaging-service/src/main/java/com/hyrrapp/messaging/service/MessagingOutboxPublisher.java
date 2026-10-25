package com.hyrrapp.messaging.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.messaging.entity.MessagingOutboxEvent;
import com.hyrrapp.messaging.repository.MessagingOutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class MessagingOutboxPublisher {

    private final MessagingOutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishEvent(String eventType, String aggregateId, Map<String, Object> payload, String correlationId) {
        try {
            String payloadJson = objectMapper.writeValueAsString(payload);

            String safeCorrelationId = (correlationId != null && !correlationId.isBlank())
                    ? correlationId
                    : (!com.hyrrapp.config.CorrelationContext.getCorrelationId().isBlank()
                    ? com.hyrrapp.config.CorrelationContext.getCorrelationId()
                    : UUID.randomUUID().toString());

            MessagingOutboxEvent outboxEvent = MessagingOutboxEvent.builder()
                    .eventType(eventType)
                    .aggregateType("MESSAGING_AGGREGATE")
                    .aggregateId(aggregateId)
                    .payloadJson(payloadJson)
                    .correlationId(safeCorrelationId)
                    .published(false)
                    .createdAt(LocalDateTime.now())
                    .build();

            outboxEventRepository.save(outboxEvent);
            log.info("Persisted transactional messaging outbox event: type={}, aggregateId={}", eventType, aggregateId);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize messaging outbox event payload for aggregateId={}", aggregateId, e);
            throw new RuntimeException("Could not serialize messaging domain event payload", e);
        }
    }
}
