package com.hyrrapp.interview.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.interview.entity.InterviewOutboxEvent;
import com.hyrrapp.interview.repository.InterviewOutboxEventRepository;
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
public class InterviewEventPublisher {

    private final InterviewOutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishEvent(String eventType, String aggregateId, Map<String, Object> payload, String correlationId) {
        try {
            String payloadJson = objectMapper.writeValueAsString(payload);

            InterviewOutboxEvent outboxEvent = InterviewOutboxEvent.builder()
                    .eventType(eventType)
                    .aggregateType("INTERVIEW")
                    .aggregateId(aggregateId)
                    .payloadJson(payloadJson)
                    .correlationId(correlationId != null ? correlationId : UUID.randomUUID().toString())
                    .published(false)
                    .createdAt(LocalDateTime.now())
                    .build();

            outboxEventRepository.save(outboxEvent);
            log.info("Persisted transactional outbox event: type={}, aggregateId={}", eventType, aggregateId);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize outbox event payload for aggregateId={}", aggregateId, e);
            throw new RuntimeException("Could not serialize domain event payload", e);
        }
    }
}
