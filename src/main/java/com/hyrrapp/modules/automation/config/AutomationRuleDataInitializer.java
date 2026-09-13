package com.hyrrapp.modules.automation.config;

import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class AutomationRuleDataInitializer implements CommandLineRunner {

    private final AutomationRuleRepository automationRuleRepository;

    @Override
    public void run(String... args) {
        if (automationRuleRepository.count() > 0) {
            log.info("Automation rules already seeded (count: {})", automationRuleRepository.count());
            return;
        }

        List<AutomationRule> defaultRules = List.of(
                // Interview Created
                AutomationRule.builder()
                        .name("Notify on Interview Created")
                        .eventType(EventType.INTERVIEW_CREATED)
                        .actionType(ActionType.CREATE_NOTIFICATION)
                        .enabled(true)
                        .priority(10)
                        .build(),
                AutomationRule.builder()
                        .name("Email on Interview Created")
                        .eventType(EventType.INTERVIEW_CREATED)
                        .actionType(ActionType.SEND_EMAIL)
                        .enabled(true)
                        .priority(20)
                        .build(),
                AutomationRule.builder()
                        .name("Sync Calendar on Interview Created")
                        .eventType(EventType.INTERVIEW_CREATED)
                        .actionType(ActionType.SYNC_CALENDAR)
                        .enabled(true)
                        .priority(30)
                        .build(),

                // Interview Rescheduled
                AutomationRule.builder()
                        .name("Notify on Interview Rescheduled")
                        .eventType(EventType.INTERVIEW_RESCHEDULED)
                        .actionType(ActionType.CREATE_NOTIFICATION)
                        .enabled(true)
                        .priority(10)
                        .build(),
                AutomationRule.builder()
                        .name("Email on Interview Rescheduled")
                        .eventType(EventType.INTERVIEW_RESCHEDULED)
                        .actionType(ActionType.SEND_EMAIL)
                        .enabled(true)
                        .priority(20)
                        .build(),
                AutomationRule.builder()
                        .name("Sync Calendar on Interview Rescheduled")
                        .eventType(EventType.INTERVIEW_RESCHEDULED)
                        .actionType(ActionType.SYNC_CALENDAR)
                        .enabled(true)
                        .priority(30)
                        .build(),

                // Interview Cancelled
                AutomationRule.builder()
                        .name("Notify on Interview Cancelled")
                        .eventType(EventType.INTERVIEW_CANCELLED)
                        .actionType(ActionType.CREATE_NOTIFICATION)
                        .enabled(true)
                        .priority(10)
                        .build(),
                AutomationRule.builder()
                        .name("Email on Interview Cancelled")
                        .eventType(EventType.INTERVIEW_CANCELLED)
                        .actionType(ActionType.SEND_EMAIL)
                        .enabled(true)
                        .priority(20)
                        .build(),
                AutomationRule.builder()
                        .name("Cancel Calendar Event on Interview Cancelled")
                        .eventType(EventType.INTERVIEW_CANCELLED)
                        .actionType(ActionType.SYNC_CALENDAR)
                        .enabled(true)
                        .priority(30)
                        .build(),

                // Application Status Changed
                AutomationRule.builder()
                        .name("Notify on Application Status Changed")
                        .eventType(EventType.APPLICATION_STATUS_CHANGED)
                        .actionType(ActionType.CREATE_NOTIFICATION)
                        .enabled(true)
                        .priority(10)
                        .build(),
                AutomationRule.builder()
                        .name("Email on Application Status Changed")
                        .eventType(EventType.APPLICATION_STATUS_CHANGED)
                        .actionType(ActionType.SEND_EMAIL)
                        .enabled(true)
                        .priority(20)
                        .build()
        );

        automationRuleRepository.saveAll(defaultRules);
        log.info("Initialized {} default automation rules", defaultRules.size());
    }
}
