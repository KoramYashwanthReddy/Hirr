package com.hyrrapp.modules.automation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.dto.AutomationRuleRequest;
import com.hyrrapp.modules.automation.dto.AutomationRuleResponse;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.service.impl.AutomationAdminServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AutomationAdminServiceTest {

    @Mock
    private AutomationRuleRepository automationRuleRepository;

    @Mock
    private AutomationExecutionRepository automationExecutionRepository;

    @InjectMocks
    private AutomationAdminServiceImpl automationAdminService;

    @Test
    @DisplayName("Should retrieve all rules")
    void testGetAllRules() {
        AutomationRule rule = AutomationRule.builder()
                .id(1L)
                .name("Rule 1")
                .eventType(EventType.APPLICATION_CREATED)
                .actionType(ActionType.CREATE_NOTIFICATION)
                .enabled(true)
                .build();

        when(automationRuleRepository.findAllByOrderByPriorityAscIdAsc()).thenReturn(List.of(rule));

        List<AutomationRuleResponse> responses = automationAdminService.getAllRules();
        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).getName()).isEqualTo("Rule 1");
    }

    @Test
    @DisplayName("Should create new rule")
    void testCreateRule() {
        AutomationRuleRequest request = AutomationRuleRequest.builder()
                .name("New Rule")
                .eventType(EventType.INTERVIEW_CREATED)
                .actionType(ActionType.SEND_EMAIL)
                .enabled(true)
                .priority(15)
                .build();

        AutomationRule saved = AutomationRule.builder()
                .id(10L)
                .name("New Rule")
                .eventType(EventType.INTERVIEW_CREATED)
                .actionType(ActionType.SEND_EMAIL)
                .enabled(true)
                .priority(15)
                .build();

        when(automationRuleRepository.save(any())).thenReturn(saved);

        AutomationRuleResponse response = automationAdminService.createRule(request);
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getName()).isEqualTo("New Rule");
    }

    @Test
    @DisplayName("Should enable and disable rule")
    void testSetRuleEnabled() {
        AutomationRule rule = AutomationRule.builder()
                .id(1L)
                .name("Rule 1")
                .enabled(true)
                .build();

        when(automationRuleRepository.findById(1L)).thenReturn(Optional.of(rule));
        when(automationRuleRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        AutomationRuleResponse disabled = automationAdminService.setRuleEnabled(1L, false);
        assertThat(disabled.isEnabled()).isFalse();

        AutomationRuleResponse enabled = automationAdminService.setRuleEnabled(1L, true);
        assertThat(enabled.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("Should retry failed execution")
    void testRetryExecution() {
        AutomationExecution execution = AutomationExecution.builder()
                .id(50L)
                .status(ExecutionStatus.FAILED)
                .build();

        when(automationExecutionRepository.findById(50L)).thenReturn(Optional.of(execution));
        when(automationExecutionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        AutomationExecutionResponse response = automationAdminService.retryExecution(50L);
        assertThat(response.getStatus()).isEqualTo(ExecutionStatus.RETRYING);
    }

    @Test
    @DisplayName("Should throw BadRequestException when retrying already successful execution")
    void testRetrySuccessExecutionThrows() {
        AutomationExecution execution = AutomationExecution.builder()
                .id(50L)
                .status(ExecutionStatus.SUCCESS)
                .build();

        when(automationExecutionRepository.findById(50L)).thenReturn(Optional.of(execution));

        assertThatThrownBy(() -> automationAdminService.retryExecution(50L))
                .isInstanceOf(BadRequestException.class);
    }
}
