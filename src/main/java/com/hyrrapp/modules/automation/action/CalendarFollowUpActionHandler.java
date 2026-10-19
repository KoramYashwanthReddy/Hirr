package com.hyrrapp.modules.automation.action;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.calendar.entity.Calendar;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class CalendarFollowUpActionHandler implements AutomationActionHandler {

    private final CalendarEventRepository calendarEventRepository;
    private final CalendarRepository calendarRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Override
    public ActionType getActionType() {
        return ActionType.SCHEDULE_FOLLOW_UP_EVENT;
    }

    @Override
    public void execute(OutboxEvent event, AutomationRule rule, AutomationExecution execution, Map<String, Object> payload) {
        if (event.getUserId() == null) {
            log.warn("CalendarFollowUpActionHandler skipped: event has no userId (EventId: {})", event.getEventId());
            return;
        }

        User user = userRepository.findById(event.getUserId()).orElse(null);
        if (user == null) {
            log.warn("CalendarFollowUpActionHandler: User ID {} no longer exists", event.getUserId());
            return;
        }

        String idempotencyKey = String.format("followup-%s-%d", event.getEventId(), rule.getId());
        Optional<CalendarEvent> existing = calendarEventRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            log.info("Follow-up event already scheduled for event {} and rule {}. Skipping.", event.getEventId(), rule.getId());
            return;
        }

        CalendarEvent parentEvent = null;
        if (event.getAggregateType() != null &&
                ("CALENDAR_EVENT".equalsIgnoreCase(event.getAggregateType()) || "CalendarEvent".equalsIgnoreCase(event.getAggregateType()))
                && event.getAggregateId() != null) {
            parentEvent = calendarEventRepository.findById(event.getAggregateId()).orElse(null);
        } else if (payload != null && payload.get("eventId") != null) {
            try {
                Long evtId = Long.valueOf(payload.get("eventId").toString());
                parentEvent = calendarEventRepository.findById(evtId).orElse(null);
            } catch (Exception ignored) {}
        }

        int offsetDays = 1;
        Integer offsetMinutes = null;
        int durationMinutes = 30;
        String titlePrefix = "Follow-up: ";
        String description = "Automated follow-up meeting scheduled via HirrApp Workflow Engine.";
        CalendarEventType type = CalendarEventType.MEETING;

        if (rule.getActionConfig() != null && !rule.getActionConfig().isBlank()) {
            try {
                JsonNode config = objectMapper.readTree(rule.getActionConfig());
                if (config.has("offsetMinutes") && config.get("offsetMinutes").isInt()) {
                    offsetMinutes = config.get("offsetMinutes").asInt();
                } else if (config.has("offsetDays") && config.get("offsetDays").isInt()) {
                    offsetDays = Math.max(1, config.get("offsetDays").asInt());
                }
                if (config.has("durationMinutes") && config.get("durationMinutes").isInt()) {
                    durationMinutes = Math.max(15, config.get("durationMinutes").asInt());
                }
                if (config.has("titlePrefix") && !config.get("titlePrefix").asText().isBlank()) {
                    titlePrefix = config.get("titlePrefix").asText();
                } else if (config.has("title") && !config.get("title").asText().isBlank()) {
                    titlePrefix = config.get("title").asText().trim() + ": ";
                }
                if (config.has("description") && !config.get("description").asText().isBlank()) {
                    description = config.get("description").asText().trim();
                }
                if (config.has("eventType") && !config.get("eventType").asText().isBlank()) {
                    try {
                        type = CalendarEventType.valueOf(config.get("eventType").asText().toUpperCase());
                    } catch (Exception ignored) {}
                }
            } catch (Exception ex) {
                log.warn("Could not parse actionConfig in rule {}: {}", rule.getId(), ex.getMessage());
            }
        }

        LocalDateTime baseTime = (parentEvent != null && parentEvent.getEndTime() != null)
                ? parentEvent.getEndTime()
                : LocalDateTime.now();

        LocalDateTime startTime = offsetMinutes != null
                ? baseTime.plusMinutes(offsetMinutes)
                : baseTime.plusDays(offsetDays);
        LocalDateTime endTime = startTime.plusMinutes(durationMinutes);

        Calendar targetCalendar = null;
        if (parentEvent != null && parentEvent.getCalendar() != null) {
            targetCalendar = parentEvent.getCalendar();
        } else {
            targetCalendar = calendarRepository.findByOwnerUserIdAndIsPrimaryTrue(user.getId())
                    .orElseGet(() -> calendarRepository.findByOwnerUserId(user.getId()).stream().findFirst().orElse(null));
        }

        if (targetCalendar == null) {
            log.warn("CalendarFollowUpActionHandler skipped: no active calendar found for user ID {}", user.getId());
            return;
        }

        String eventTitle = parentEvent != null && parentEvent.getTitle() != null
                ? titlePrefix + parentEvent.getTitle()
                : titlePrefix + payload.getOrDefault("title", "Review");

        CalendarEvent followUp = CalendarEvent.builder()
                .calendar(targetCalendar)
                .title(eventTitle)
                .description(description)
                .eventType(type)
                .startTime(startTime)
                .endTime(endTime)
                .isAllDay(false)
                .timezone(targetCalendar.getTimezone() != null ? targetCalendar.getTimezone() : "UTC")
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(user)
                .parentEventId(parentEvent != null ? parentEvent.getId() : null)
                .idempotencyKey(idempotencyKey)
                .color("#3B82F6")
                .build();

        CalendarEvent saved = calendarEventRepository.save(followUp);
        log.info("CalendarFollowUpActionHandler created follow-up event ID {} for parent {} (Rule: {})",
                saved.getId(), parentEvent != null ? parentEvent.getId() : "N/A", rule.getName());
    }
}
