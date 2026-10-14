package com.hyrrapp.modules.automation.service;

import com.hyrrapp.modules.automation.config.AutomationProperties;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AutomationDeliveryClaimServiceTest {
    @Mock OutboxEventRepository outbox;
    @Mock AutomationExecutionRepository executions;
    private AutomationDeliveryClaimService claims;
    private final LocalDateTime now = LocalDateTime.of(2026, 10, 13, 12, 0);

    @BeforeEach void setUp() { AutomationProperties p = new AutomationProperties(); p.setClaimLeaseSeconds(60); p.setMaxAttempts(3); claims = new AutomationDeliveryClaimService(outbox, executions, p); }

    @Test void claimCreatesRunningExecutionWithLeaseAndToken() {
        OutboxEvent event = OutboxEvent.builder().eventId("evt-1").userId(5L).build();
        AutomationRule rule = AutomationRule.builder().id(9L).eventType(EventType.APPLICATION_CREATED).actionType(ActionType.SEND_EMAIL).workflowVersion(2).build();
        when(executions.findWithLockByEventIdAndRuleIdAndActionType("evt-1", 9L, ActionType.SEND_EMAIL)).thenReturn(Optional.empty());
        when(executions.save(any())).thenAnswer(i -> { AutomationExecution e = i.getArgument(0); e.setId(11L); return e; });
        var result = claims.claimExecution(event, rule, now);
        assertThat(result).isPresent();
        assertThat(result.get().execution().getStatus()).isEqualTo(ExecutionStatus.RUNNING);
        assertThat(result.get().execution().getClaimToken()).isNotBlank();
        assertThat(result.get().execution().getClaimUntil()).isEqualTo(now.plusSeconds(60));
    }

    @Test void staleCompletionCannotOverwriteNewerWorker() {
        when(executions.findByIdAndClaimToken(11L, "stale")).thenReturn(Optional.empty());
        assertThat(claims.completeExecution(11L, "stale", true, null, null)).isFalse();
        verify(executions, never()).save(any());
    }

    @Test void runningExecutionIsNotClaimedAgainWhileLeaseIsValid() {
        AutomationExecution execution = AutomationExecution.builder().id(11L).eventId("evt-1").ruleId(9L).actionType(ActionType.SEND_EMAIL).status(ExecutionStatus.RUNNING).attemptCount(1).claimUntil(now.plusSeconds(30)).build();
        when(executions.findWithLockByEventIdAndRuleIdAndActionType("evt-1", 9L, ActionType.SEND_EMAIL)).thenReturn(Optional.of(execution));
        var result = claims.claimExecution(OutboxEvent.builder().eventId("evt-1").build(), AutomationRule.builder().id(9L).actionType(ActionType.SEND_EMAIL).build(), now);
        assertThat(result).isEmpty();
    }
}
