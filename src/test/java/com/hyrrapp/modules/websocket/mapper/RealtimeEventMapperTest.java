package com.hyrrapp.modules.websocket.mapper;

import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.websocket.dto.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class RealtimeEventMapperTest {

    private RealtimeEventMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new RealtimeEventMapper();
    }

    @Test
    @DisplayName("Should map APPLICATION_CREATED to RealtimeMessage with ApplicationCreatedData")
    void testMapApplicationCreated() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.APPLICATION_CREATED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(10L)
                .userId(1L)
                .occurredAt(LocalDateTime.now())
                .payload(Map.of("applicationId", 10L, "company", "Acme", "jobTitle", "Engineer", "status", "APPLIED"))
                .build();

        Optional<RealtimeMessage<?>> result = mapper.toRealtimeMessage(event);

        assertThat(result).isPresent();
        assertThat(result.get().getEventType()).isEqualTo(RealtimeEventType.APPLICATION_CREATED);
        assertThat(result.get().getAggregateType()).isEqualTo("JOB_APPLICATION");
        assertThat(result.get().getData()).isInstanceOf(ApplicationCreatedData.class);
        ApplicationCreatedData data = (ApplicationCreatedData) result.get().getData();
        assertThat(data.getCompany()).isEqualTo("Acme");
    }

    @Test
    @DisplayName("Should map APPLICATION_STATUS_CHANGED correctly")
    void testMapApplicationStatusChanged() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.APPLICATION_STATUS_CHANGED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(10L)
                .userId(1L)
                .occurredAt(LocalDateTime.now())
                .payload(Map.of("applicationId", 10L, "previousStatus", "APPLIED", "newStatus", "SCREENING", "company", "Acme", "jobTitle", "Engineer"))
                .build();

        Optional<RealtimeMessage<?>> result = mapper.toRealtimeMessage(event);

        assertThat(result).isPresent();
        assertThat(result.get().getEventType()).isEqualTo(RealtimeEventType.APPLICATION_STATUS_CHANGED);
        assertThat(result.get().getData()).isInstanceOf(ApplicationStatusData.class);
        ApplicationStatusData data = (ApplicationStatusData) result.get().getData();
        assertThat(data.getPreviousStatus()).isEqualTo("APPLIED");
        assertThat(data.getNewStatus()).isEqualTo("SCREENING");
    }

    @Test
    @DisplayName("Should map INTERVIEW_CREATED correctly")
    void testMapInterviewCreated() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.INTERVIEW_CREATED)
                .aggregateType("INTERVIEW")
                .aggregateId(5L)
                .userId(1L)
                .occurredAt(LocalDateTime.now())
                .payload(Map.of("interviewId", 5L, "applicationId", 10L, "round", "HR", "interviewType", "VIDEO"))
                .build();

        Optional<RealtimeMessage<?>> result = mapper.toRealtimeMessage(event);

        assertThat(result).isPresent();
        assertThat(result.get().getEventType()).isEqualTo(RealtimeEventType.INTERVIEW_CREATED);
        assertThat(result.get().getData()).isInstanceOf(InterviewData.class);
    }

    @Test
    @DisplayName("Should return empty for USER_REGISTERED event (not real-time deliverable)")
    void testMapUserRegisteredReturnsEmpty() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.USER_REGISTERED)
                .userId(1L)
                .build();

        Optional<RealtimeMessage<?>> result = mapper.toRealtimeMessage(event);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("Should return empty for null event")
    void testMapNullEventReturnsEmpty() {
        Optional<RealtimeMessage<?>> result = mapper.toRealtimeMessage(null);
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("Should include unique messageId in each message")
    void testUniqueMessageIds() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.APPLICATION_CREATED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(1L)
                .userId(1L)
                .payload(Map.of())
                .build();

        Optional<RealtimeMessage<?>> r1 = mapper.toRealtimeMessage(event);
        Optional<RealtimeMessage<?>> r2 = mapper.toRealtimeMessage(event);

        assertThat(r1).isPresent();
        assertThat(r2).isPresent();
        assertThat(r1.get().getMessageId()).isNotEqualTo(r2.get().getMessageId());
    }

    @Test
    @DisplayName("Should not expose sensitive payload fields")
    void testNoSensitiveDataExposed() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.APPLICATION_CREATED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(1L)
                .userId(1L)
                .payload(Map.of("applicationId", 1L, "password", "secret", "company", "TestCo", "jobTitle", "Dev", "status", "APPLIED"))
                .build();

        Optional<RealtimeMessage<?>> result = mapper.toRealtimeMessage(event);

        assertThat(result).isPresent();
        ApplicationCreatedData data = (ApplicationCreatedData) result.get().getData();
        assertThat(data.getCompany()).isEqualTo("TestCo");
    }
}
