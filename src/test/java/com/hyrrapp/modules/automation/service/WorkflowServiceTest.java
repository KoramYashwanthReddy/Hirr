package com.hyrrapp.modules.automation.service;

import com.hyrrapp.modules.automation.dto.WorkflowRequest;
import com.hyrrapp.modules.automation.dto.WorkflowResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.automation.engine.ConditionEvaluator;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkflowServiceTest {
    @Mock AutomationRuleRepository rules;
    @Mock AutomationExecutionRepository executions;
    @Mock ConditionEvaluator conditions;
    private WorkflowService service;
    private final UserPrincipal owner = UserPrincipal.builder().id(42L).email("owner@example.com").build();

    @BeforeEach void setUp() { service = new WorkflowService(rules, executions, new WorkflowCatalog(), conditions, new ObjectMapper()); }

    @Test void createAlwaysUsesAuthenticatedOwnerAndStartsDraft() {
        when(conditions.validate(any())).thenReturn(java.util.List.of());
        when(rules.save(any())).thenAnswer(invocation -> { AutomationRule r = invocation.getArgument(0); r.setId(7L); return r; });
        WorkflowResponse response = service.create(owner, request());
        assertThat(response.getStatus()).isEqualTo("DRAFT");
        verify(rules).save(argThat(r -> r.getOwnerUserId().equals(42L) && !r.isEnabled()));
    }

    @Test void otherOwnerCannotReadWorkflow() {
        when(rules.findByIdAndOwnerUserId(7L, 42L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(owner, 7L)).isInstanceOf(RuntimeException.class);
    }

    @Test void unsupportedCalendarActionIsRejected() {
        WorkflowRequest q = request(); q.setActionType(ActionType.SYNC_CALENDAR);
        assertThatThrownBy(() -> service.create(owner, q)).hasMessageContaining("Unsupported workflow action");
        verifyNoInteractions(rules);
    }

    private WorkflowRequest request() { WorkflowRequest q = new WorkflowRequest(); q.setName("Notify me"); q.setEventType(EventType.APPLICATION_CREATED); q.setActionType(ActionType.CREATE_NOTIFICATION); return q; }
}
