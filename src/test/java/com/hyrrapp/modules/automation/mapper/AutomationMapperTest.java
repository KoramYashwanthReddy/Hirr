package com.hyrrapp.modules.automation.mapper;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.dto.AutomationRuleResponse;
import com.hyrrapp.modules.automation.dto.OutboxEventResponse;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AutomationMapperTest {

    @Test
    @DisplayName("Should map AutomationRule to AutomationRuleResponse")
    void testToRuleResponse() {
        AutomationRule rule = AutomationRule.builder()
                .id(1L)
                .name("Rule 1")
                .eventType(EventType.INTERVIEW_CREATED)
                .actionType(ActionType.CREATE_NOTIFICATION)
                .enabled(true)
                .priority(10)
                .conditions("[{\"field\":\"status\",\"operator\":\"EQUALS\",\"value\":\"INTERVIEW\"}]")
                .actionConfig("{\"template\":\"INTERVIEW_SCHEDULED\"}")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        AutomationRuleResponse response = AutomationMapper.toRuleResponse(rule);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getName()).isEqualTo("Rule 1");
        assertThat(response.getEventType()).isEqualTo(EventType.INTERVIEW_CREATED);
        assertThat(response.getActionType()).isEqualTo(ActionType.CREATE_NOTIFICATION);
        assertThat(response.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("Should map AutomationExecution to AutomationExecutionResponse and PageResponse")
    void testToExecutionResponseAndPage() {
        AutomationExecution exec = AutomationExecution.builder()
                .id(10L)
                .eventId("event-123")
                .ruleId(1L)
                .actionType(ActionType.SEND_EMAIL)
                .userId(5L)
                .status(ExecutionStatus.SUCCESS)
                .attemptCount(1)
                .createdAt(LocalDateTime.now())
                .build();

        AutomationExecutionResponse response = AutomationMapper.toExecutionResponse(exec);
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getEventId()).isEqualTo("event-123");
        assertThat(response.getStatus()).isEqualTo(ExecutionStatus.SUCCESS);

        PageResponse<AutomationExecutionResponse> pageResponse =
                AutomationMapper.toExecutionPageResponse(new PageImpl<>(List.of(exec), PageRequest.of(0, 10), 1));
        assertThat(pageResponse).isNotNull();
        assertThat(pageResponse.getContent()).hasSize(1);
        assertThat(pageResponse.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should map OutboxEvent to OutboxEventResponse")
    void testToOutboxEventResponse() {
        OutboxEvent event = OutboxEvent.builder()
                .id(100L)
                .eventId("event-uuid-456")
                .eventType(EventType.APPLICATION_CREATED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(50L)
                .userId(1L)
                .status(OutboxStatus.PROCESSED)
                .attemptCount(1)
                .occurredAt(LocalDateTime.now())
                .processedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .build();

        OutboxEventResponse response = AutomationMapper.toOutboxEventResponse(event);
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getEventId()).isEqualTo("event-uuid-456");
        assertThat(response.getStatus()).isEqualTo(OutboxStatus.PROCESSED);
    }
}
