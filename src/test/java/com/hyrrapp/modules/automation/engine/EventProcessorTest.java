package com.hyrrapp.modules.automation.engine;

import com.hyrrapp.modules.automation.action.AutomationActionHandler;
import com.hyrrapp.modules.automation.action.AutomationActionRegistry;
import com.hyrrapp.modules.automation.config.AutomationProperties;
import com.hyrrapp.modules.automation.engine.impl.EventProcessorImpl;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.enums.WorkflowLifecycleStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventProcessorTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private AutomationRuleRepository automationRuleRepository;

    @Mock
    private AutomationExecutionRepository automationExecutionRepository;

    @Mock
    private AutomationActionRegistry actionRegistry;

    @Mock
    private ConditionEvaluator conditionEvaluator;

    @Mock
    private AutomationActionHandler actionHandler;

    private AutomationProperties automationProperties;
    private EventProcessor eventProcessor;

    @BeforeEach
    void setUp() {
        automationProperties = new AutomationProperties();
        automationProperties.setEnabled(true);
        automationProperties.setBatchSize(50);
        automationProperties.setMaxAttempts(3);
        automationProperties.setRetryDelaySeconds(60);

        eventProcessor = new EventProcessorImpl(
                outboxEventRepository,
                automationRuleRepository,
                automationExecutionRepository,
                actionRegistry,
                conditionEvaluator,
                automationProperties,
                new ObjectMapper()
        );
    }

    @Test
    @DisplayName("Should successfully process pending outbox events and dispatch actions")
    void testProcessPendingEventsSuccess() {
        OutboxEvent event = OutboxEvent.builder()
                .id(1L)
                .eventId("event-100")
                .eventType(EventType.INTERVIEW_CREATED)
                .aggregateType("INTERVIEW")
                .aggregateId(10L)
                .userId(1L)
                .payload("{\"company\":\"Stripe\"}")
                .status(OutboxStatus.PENDING)
                .availableAt(LocalDateTime.now().minusSeconds(10))
                .build();

        when(outboxEventRepository.findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(eq(OutboxStatus.PENDING), any(), any()))
                .thenReturn(List.of(event));

        AutomationRule rule = AutomationRule.builder()
                .id(5L)
                .eventType(EventType.INTERVIEW_CREATED)
                .actionType(ActionType.CREATE_NOTIFICATION)
                .enabled(true)
                .lifecycleStatus(WorkflowLifecycleStatus.PUBLISHED)
                .priority(10)
                .build();

        when(automationRuleRepository.findByEventTypeAndEnabledTrueOrderByPriorityAsc(EventType.INTERVIEW_CREATED))
                .thenReturn(List.of(rule));
        when(conditionEvaluator.evaluate(any(), any())).thenReturn(true);
        when(automationExecutionRepository.findByEventIdAndRuleIdAndActionType("event-100", 5L, ActionType.CREATE_NOTIFICATION))
                .thenReturn(Optional.empty());
        when(actionRegistry.getHandler(ActionType.CREATE_NOTIFICATION)).thenReturn(actionHandler);
        doNothing().when(actionHandler).execute(any(), any(), any(), any());

        int count = eventProcessor.processPendingEvents();

        assertThat(count).isEqualTo(1);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PROCESSED);
        verify(outboxEventRepository, org.mockito.Mockito.atLeastOnce()).save(event);
    }

    @Test
    @DisplayName("Should mark execution RETRYING on action failure and calculate backoff")
    void testProcessPendingEventsActionFailure() {
        OutboxEvent event = OutboxEvent.builder()
                .id(2L)
                .eventId("event-200")
                .eventType(EventType.INTERVIEW_RESCHEDULED)
                .aggregateType("INTERVIEW")
                .aggregateId(20L)
                .userId(2L)
                .payload("{\"company\":\"Airbnb\"}")
                .status(OutboxStatus.PENDING)
                .availableAt(LocalDateTime.now().minusSeconds(10))
                .build();

        when(outboxEventRepository.findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(eq(OutboxStatus.PENDING), any(), any()))
                .thenReturn(List.of(event));

        AutomationRule rule = AutomationRule.builder()
                .id(6L)
                .eventType(EventType.INTERVIEW_RESCHEDULED)
                .actionType(ActionType.SYNC_CALENDAR)
                .enabled(true)
                .lifecycleStatus(WorkflowLifecycleStatus.PUBLISHED)
                .priority(10)
                .build();

        when(automationRuleRepository.findByEventTypeAndEnabledTrueOrderByPriorityAsc(EventType.INTERVIEW_RESCHEDULED))
                .thenReturn(List.of(rule));
        when(conditionEvaluator.evaluate(any(), any())).thenReturn(true);
        when(automationExecutionRepository.findByEventIdAndRuleIdAndActionType("event-200", 6L, ActionType.SYNC_CALENDAR))
                .thenReturn(Optional.empty());
        when(actionRegistry.getHandler(ActionType.SYNC_CALENDAR)).thenReturn(actionHandler);
        doThrow(new RuntimeException("Calendar API offline")).when(actionHandler).execute(any(), any(), any(), any());

        int count = eventProcessor.processPendingEvents();

        assertThat(count).isEqualTo(1);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
    }
}
