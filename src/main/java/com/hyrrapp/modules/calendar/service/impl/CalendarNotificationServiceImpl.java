package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.CalendarNotificationPreferenceDto;
import com.hyrrapp.modules.calendar.dto.CalendarReminderDto;
import com.hyrrapp.modules.calendar.dto.UpdateCalendarNotificationPreferenceRequest;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.CalendarParticipantRepository;
import com.hyrrapp.modules.calendar.repository.CalendarReminderRepository;
import com.hyrrapp.modules.calendar.service.CalendarNotificationService;
import com.hyrrapp.modules.calendar.service.CalendarTimezoneService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarNotificationServiceImpl implements CalendarNotificationService {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy 'at' hh:mm a");

    private final CalendarReminderRepository calendarReminderRepository;
    private final CalendarParticipantRepository calendarParticipantRepository;
    private final NotificationService notificationService;
    private final NotificationPreferenceRepository notificationPreferenceRepository;
    private final UserRepository userRepository;
    private final CalendarTimezoneService calendarTimezoneService;

    private User getUserByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new ResourceNotFoundException("Authenticated user is required");
        }
        return userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    private void sendNotificationSafely(CreateNotificationCommand cmd) {
        try {
            notificationService.createNotification(cmd);
        } catch (Exception ex) {
            log.warn("Failed to create calendar notification for user {}: {}", cmd.getUserId(), ex.getMessage());
        }
    }

    @Override
    @Transactional
    public void notifyEventCreated(CalendarEvent event) {
        if (event == null) return;
        List<User> recipients = getEligibleRecipientsForEvent(event, false);
        String eventTitle = event.getTitle() != null ? event.getTitle() : "Event";
        String timeStr = formatEventTime(event.getStartTime(), event.getEndTime(), event.getTimezone());
        String meetingInfo = formatMeetingInfo(event.getMeetingMode(), event.getMeetingLink(), event.getLocation(), event.getDialInNumber(), event.getDialInPin());

        for (User recipient : recipients) {
            String idempotencyKey = String.format("notif-ev-created-%d-u-%d", event.getId(), recipient.getId());
            CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                    .userId(recipient.getId())
                    .type(NotificationType.CALENDAR_EVENT_CREATED)
                    .title("Event Scheduled: " + eventTitle)
                    .message(String.format("You have a scheduled calendar event '%s' on %s.%s", eventTitle, timeStr, meetingInfo))
                    .relatedResourceType(RelatedResourceType.CALENDAR_EVENT)
                    .relatedResourceId(event.getId())
                    .idempotencyKey(idempotencyKey)
                    .build();
            sendNotificationSafely(cmd);
        }
    }

    @Override
    @Transactional
    public void notifyEventUpdated(CalendarEvent event) {
        if (event == null) return;
        List<User> recipients = getEligibleRecipientsForEvent(event, false);
        String eventTitle = event.getTitle() != null ? event.getTitle() : "Event";
        String timeStr = formatEventTime(event.getStartTime(), event.getEndTime(), event.getTimezone());
        String meetingInfo = formatMeetingInfo(event.getMeetingMode(), event.getMeetingLink(), event.getLocation(), event.getDialInNumber(), event.getDialInPin());

        for (User recipient : recipients) {
            String idempotencyKey = String.format("notif-ev-updated-%d-u-%d-ts-%d",
                    event.getId(), recipient.getId(), System.currentTimeMillis() / 1000);
            CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                    .userId(recipient.getId())
                    .type(NotificationType.CALENDAR_EVENT_UPDATED)
                    .title("Event Updated: " + eventTitle)
                    .message(String.format("Calendar event '%s' has been updated. Scheduled time: %s.%s", eventTitle, timeStr, meetingInfo))
                    .relatedResourceType(RelatedResourceType.CALENDAR_EVENT)
                    .relatedResourceId(event.getId())
                    .idempotencyKey(idempotencyKey)
                    .build();
            sendNotificationSafely(cmd);
        }
    }

    @Override
    @Transactional
    public void notifyEventRescheduled(CalendarEvent event, LocalDateTime oldStart, LocalDateTime oldEnd, String reason) {
        if (event == null) return;
        List<User> recipients = getEligibleRecipientsForEvent(event, false);
        String eventTitle = event.getTitle() != null ? event.getTitle() : "Event";
        String newTimeStr = formatEventTime(event.getStartTime(), event.getEndTime(), event.getTimezone());
        String reasonStr = (reason != null && !reason.isBlank()) ? " Reason: " + reason : "";
        String meetingInfo = formatMeetingInfo(event.getMeetingMode(), event.getMeetingLink(), event.getLocation(), event.getDialInNumber(), event.getDialInPin());

        for (User recipient : recipients) {
            String idempotencyKey = String.format("notif-ev-resched-%d-u-%d-v-%d",
                    event.getId(), recipient.getId(), event.getVersion() != null ? event.getVersion() : 1);
            CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                    .userId(recipient.getId())
                    .type(NotificationType.CALENDAR_EVENT_RESCHEDULED)
                    .title("Event Rescheduled: " + eventTitle)
                    .message(String.format("Calendar event '%s' has been rescheduled to %s.%s%s", eventTitle, newTimeStr, reasonStr, meetingInfo))
                    .relatedResourceType(RelatedResourceType.CALENDAR_EVENT)
                    .relatedResourceId(event.getId())
                    .idempotencyKey(idempotencyKey)
                    .build();
            sendNotificationSafely(cmd);
        }
    }

    @Override
    @Transactional
    public void notifyEventCancelled(CalendarEvent event, String reason) {
        if (event == null) return;
        List<User> recipients = getEligibleRecipientsForEvent(event, false);
        String eventTitle = event.getTitle() != null ? event.getTitle() : "Event";
        String reasonStr = (reason != null && !reason.isBlank()) ? " Reason: " + reason : "";

        for (User recipient : recipients) {
            String idempotencyKey = String.format("notif-ev-cancel-%d-u-%d", event.getId(), recipient.getId());
            CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                    .userId(recipient.getId())
                    .type(NotificationType.CALENDAR_EVENT_CANCELLED)
                    .title("Event Cancelled: " + eventTitle)
                    .message(String.format("Calendar event '%s' has been cancelled.%s", eventTitle, reasonStr))
                    .relatedResourceType(RelatedResourceType.CALENDAR_EVENT)
                    .relatedResourceId(event.getId())
                    .idempotencyKey(idempotencyKey)
                    .build();
            sendNotificationSafely(cmd);
        }
    }

    @Override
    @Transactional
    public void notifyParticipantInvited(CalendarParticipant participant) {
        if (participant == null || participant.getEvent() == null) return;
        User user = participant.getUser();
        if (user == null && participant.getEmail() != null) {
            user = userRepository.findByEmail(participant.getEmail().trim().toLowerCase()).orElse(null);
        }
        if (user == null) return;

        CalendarEvent event = participant.getEvent();
        String eventTitle = event.getTitle() != null ? event.getTitle() : "Event";
        String timeStr = formatEventTime(event.getStartTime(), event.getEndTime(), event.getTimezone());
        String meetingInfo = formatMeetingInfo(event.getMeetingMode(), event.getMeetingLink(), event.getLocation(), event.getDialInNumber(), event.getDialInPin());

        String idempotencyKey = String.format("notif-part-invite-%d-u-%d", participant.getId(), user.getId());
        CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                .userId(user.getId())
                .type(NotificationType.CALENDAR_PARTICIPANT_INVITED)
                .title("Invitation: " + eventTitle)
                .message(String.format("You have been invited to '%s' on %s.%s", eventTitle, timeStr, meetingInfo))
                .relatedResourceType(RelatedResourceType.CALENDAR_EVENT)
                .relatedResourceId(event.getId())
                .idempotencyKey(idempotencyKey)
                .build();
        sendNotificationSafely(cmd);
    }

    @Override
    @Transactional
    public void notifyInvitationResponse(CalendarParticipant participant, CalendarParticipantStatus status) {
        if (participant == null || participant.getEvent() == null) return;
        CalendarEvent event = participant.getEvent();
        User organizer = event.getCalendar() != null ? event.getCalendar().getOwnerUser() : null;
        if (organizer == null) return;

        String responderName = participant.getName() != null ? participant.getName() : participant.getEmail();
        String eventTitle = event.getTitle() != null ? event.getTitle() : "Event";
        NotificationType notifType = (status == CalendarParticipantStatus.ACCEPTED)
                ? NotificationType.CALENDAR_INVITATION_ACCEPTED
                : NotificationType.CALENDAR_INVITATION_DECLINED;

        String idempotencyKey = String.format("notif-rsvp-%d-st-%s", participant.getId(), status.name());
        CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                .userId(organizer.getId())
                .type(notifType)
                .title(String.format("RSVP %s: %s", status.name(), eventTitle))
                .message(String.format("%s has %s the invitation for event '%s'.", responderName, status.name().toLowerCase(), eventTitle))
                .relatedResourceType(RelatedResourceType.CALENDAR_EVENT)
                .relatedResourceId(event.getId())
                .idempotencyKey(idempotencyKey)
                .build();
        sendNotificationSafely(cmd);
    }

    @Override
    @Transactional
    public void notifyAttendanceRecorded(CalendarParticipant participant, AttendanceStatus status) {
        if (participant == null || participant.getEvent() == null) return;
        User user = participant.getUser();
        if (user == null && participant.getEmail() != null) {
            user = userRepository.findByEmail(participant.getEmail().trim().toLowerCase()).orElse(null);
        }
        if (user == null) return;

        CalendarEvent event = participant.getEvent();
        String eventTitle = event.getTitle() != null ? event.getTitle() : "Event";
        String idempotencyKey = String.format("notif-attend-%d-st-%s", participant.getId(), status.name());
        CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                .userId(user.getId())
                .type(NotificationType.CALENDAR_ATTENDANCE_RECORDED)
                .title("Attendance Recorded: " + eventTitle)
                .message(String.format("Your attendance for '%s' was recorded as: %s.", eventTitle, status.name()))
                .relatedResourceType(RelatedResourceType.CALENDAR_EVENT)
                .relatedResourceId(event.getId())
                .idempotencyKey(idempotencyKey)
                .build();
        sendNotificationSafely(cmd);
    }

    @Override
    @Transactional
    public void notifyInterviewScheduled(Interview interview) {
        if (interview == null) return;
        List<User> recipients = getEligibleRecipientsForInterview(interview);
        String jobTitle = (interview.getApplication() != null && interview.getApplication().getJobTitle() != null)
                ? interview.getApplication().getJobTitle() : "Position";
        String timeStr = interview.getScheduledAt() != null ? interview.getScheduledAt().format(TIME_FORMATTER) : "TBD";
        String meetingInfo = formatMeetingInfo(interview.getMeetingMode(), interview.getMeetingLink(), interview.getLocation(), interview.getDialInNumber(), interview.getDialInPin());

        for (User recipient : recipients) {
            String idempotencyKey = String.format("notif-intv-sched-%d-u-%d", interview.getId(), recipient.getId());
            CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                    .userId(recipient.getId())
                    .type(NotificationType.INTERVIEW_CREATED)
                    .title("Interview Scheduled: " + jobTitle)
                    .message(String.format("An interview for '%s' has been scheduled on %s.%s", jobTitle, timeStr, meetingInfo))
                    .relatedResourceType(RelatedResourceType.INTERVIEW)
                    .relatedResourceId(interview.getId())
                    .idempotencyKey(idempotencyKey)
                    .build();
            sendNotificationSafely(cmd);
        }
    }

    @Override
    @Transactional
    public void notifyInterviewRescheduled(Interview interview, LocalDateTime oldScheduledAt) {
        if (interview == null) return;
        List<User> recipients = getEligibleRecipientsForInterview(interview);
        String jobTitle = (interview.getApplication() != null && interview.getApplication().getJobTitle() != null)
                ? interview.getApplication().getJobTitle() : "Position";
        String newTimeStr = interview.getScheduledAt() != null ? interview.getScheduledAt().format(TIME_FORMATTER) : "TBD";
        String meetingInfo = formatMeetingInfo(interview.getMeetingMode(), interview.getMeetingLink(), interview.getLocation(), interview.getDialInNumber(), interview.getDialInPin());

        for (User recipient : recipients) {
            String idempotencyKey = String.format("notif-intv-resched-%d-u-%d-ts-%d",
                    interview.getId(), recipient.getId(), System.currentTimeMillis() / 1000);
            CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                    .userId(recipient.getId())
                    .type(NotificationType.INTERVIEW_RESCHEDULED)
                    .title("Interview Rescheduled: " + jobTitle)
                    .message(String.format("Interview for '%s' has been rescheduled to %s.%s", jobTitle, newTimeStr, meetingInfo))
                    .relatedResourceType(RelatedResourceType.INTERVIEW)
                    .relatedResourceId(interview.getId())
                    .idempotencyKey(idempotencyKey)
                    .build();
            sendNotificationSafely(cmd);
        }
    }

    @Override
    @Transactional
    public void notifyInterviewCancelled(Interview interview, String reason) {
        if (interview == null) return;
        List<User> recipients = getEligibleRecipientsForInterview(interview);
        String jobTitle = (interview.getApplication() != null && interview.getApplication().getJobTitle() != null)
                ? interview.getApplication().getJobTitle() : "Position";
        String reasonStr = (reason != null && !reason.isBlank()) ? " Reason: " + reason : "";

        for (User recipient : recipients) {
            String idempotencyKey = String.format("notif-intv-cancel-%d-u-%d", interview.getId(), recipient.getId());
            CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                    .userId(recipient.getId())
                    .type(NotificationType.INTERVIEW_CANCELLED)
                    .title("Interview Cancelled: " + jobTitle)
                    .message(String.format("Interview for '%s' has been cancelled.%s", jobTitle, reasonStr))
                    .relatedResourceType(RelatedResourceType.INTERVIEW)
                    .relatedResourceId(interview.getId())
                    .idempotencyKey(idempotencyKey)
                    .build();
            sendNotificationSafely(cmd);
        }
    }

    @Override
    @Transactional
    public void scheduleDefaultReminders(CalendarEvent event) {
        if (event == null || event.getStatus() == CalendarEventStatus.CANCELLED) return;
        List<User> recipients = getEligibleRecipientsForEvent(event, true);
        LocalDateTime eventStart = event.getStartTime();
        if (eventStart == null || eventStart.isBefore(LocalDateTime.now())) return;

        int scheduleVersion = (event.getVersion() != null) ? event.getVersion().intValue() : 1;

        for (User recipient : recipients) {
            int leadMinutes = getUserReminderLeadTime(recipient);
            int[] intervals = new int[]{leadMinutes, 60, 1440}; // configured lead, 1h, 24h
            for (int minutes : intervals) {
                LocalDateTime remindAt = eventStart.minusMinutes(minutes);
                if (remindAt.isAfter(LocalDateTime.now())) {
                    String idempotencyKey = String.format("rem-ev-%d-u-%d-m-%d-v-%d",
                            event.getId(), recipient.getId(), minutes, scheduleVersion);
                    if (calendarReminderRepository.findByIdempotencyKey(idempotencyKey).isEmpty()) {
                        CalendarReminder reminder = CalendarReminder.builder()
                                .event(event)
                                .user(recipient)
                                .remindAt(remindAt)
                                .reminderMinutesBefore(minutes)
                                .status(CalendarReminderStatus.PENDING)
                                .channel(CalendarReminderChannel.BOTH)
                                .scheduleVersion(scheduleVersion)
                                .idempotencyKey(idempotencyKey)
                                .build();
                        calendarReminderRepository.save(reminder);
                        log.debug("Scheduled reminder for event {} user {} at {}", event.getId(), recipient.getId(), remindAt);
                    }
                }
            }
        }
    }

    @Override
    @Transactional
    public void scheduleInterviewReminders(Interview interview) {
        if (interview == null || interview.getScheduledAt() == null) return;
        List<User> recipients = getEligibleRecipientsForInterview(interview);
        LocalDateTime interviewStart = interview.getScheduledAt();
        if (interviewStart.isBefore(LocalDateTime.now())) return;

        for (User recipient : recipients) {
            int leadMinutes = getUserReminderLeadTime(recipient);
            int[] intervals = new int[]{leadMinutes, 60, 1440};
            for (int minutes : intervals) {
                LocalDateTime remindAt = interviewStart.minusMinutes(minutes);
                if (remindAt.isAfter(LocalDateTime.now())) {
                    String idempotencyKey = String.format("rem-intv-%d-u-%d-m-%d-ts-%d",
                            interview.getId(), recipient.getId(), minutes, interviewStart.hashCode());
                    if (calendarReminderRepository.findByIdempotencyKey(idempotencyKey).isEmpty()) {
                        CalendarReminder reminder = CalendarReminder.builder()
                                .interview(interview)
                                .user(recipient)
                                .remindAt(remindAt)
                                .reminderMinutesBefore(minutes)
                                .status(CalendarReminderStatus.PENDING)
                                .channel(CalendarReminderChannel.BOTH)
                                .scheduleVersion(1)
                                .idempotencyKey(idempotencyKey)
                                .build();
                        calendarReminderRepository.save(reminder);
                        log.debug("Scheduled reminder for interview {} user {} at {}", interview.getId(), recipient.getId(), remindAt);
                    }
                }
            }
        }
    }

    @Override
    @Transactional
    public void invalidateRemindersForEvent(Long eventId) {
        if (eventId == null) return;
        List<CalendarReminder> activeReminders = calendarReminderRepository.findByEventIdAndStatusIn(
                eventId, List.of(CalendarReminderStatus.PENDING, CalendarReminderStatus.RETRY_PENDING));
        for (CalendarReminder r : activeReminders) {
            r.setStatus(CalendarReminderStatus.CANCELLED);
        }
        calendarReminderRepository.saveAll(activeReminders);
        log.info("Invalidated {} pending reminders for event ID {}", activeReminders.size(), eventId);
    }

    @Override
    @Transactional
    public void invalidateRemindersForUserAndEvent(Long userId, Long eventId) {
        if (userId == null || eventId == null) return;
        List<CalendarReminder> activeReminders = calendarReminderRepository.findByEventIdAndUserIdAndStatusIn(
                eventId, userId, List.of(CalendarReminderStatus.PENDING, CalendarReminderStatus.RETRY_PENDING));
        for (CalendarReminder r : activeReminders) {
            r.setStatus(CalendarReminderStatus.CANCELLED);
        }
        calendarReminderRepository.saveAll(activeReminders);
        log.info("Invalidated {} pending reminders for user ID {} and event ID {}", activeReminders.size(), userId, eventId);
    }

    @Override
    @Transactional
    public void invalidateRemindersForInterview(Long interviewId) {
        if (interviewId == null) return;
        List<CalendarReminder> activeReminders = calendarReminderRepository.findByInterviewIdAndStatusIn(
                interviewId, List.of(CalendarReminderStatus.PENDING, CalendarReminderStatus.RETRY_PENDING));
        for (CalendarReminder r : activeReminders) {
            r.setStatus(CalendarReminderStatus.CANCELLED);
        }
        calendarReminderRepository.saveAll(activeReminders);
        log.info("Invalidated {} pending reminders for interview ID {}", activeReminders.size(), interviewId);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CalendarReminderDto> getUserReminders(String userEmail, Pageable pageable) {
        User user = getUserByEmail(userEmail);
        Page<CalendarReminder> page = calendarReminderRepository.findByUserIdOrderByRemindAtDesc(user.getId(), pageable);
        return PageResponse.of(page, this::toDto);
    }

    @Override
    @Transactional
    public void cancelReminder(Long reminderId, String userEmail) {
        User user = getUserByEmail(userEmail);
        CalendarReminder reminder = calendarReminderRepository.findById(reminderId)
                .orElseThrow(() -> new ResourceNotFoundException("Reminder not found with ID: " + reminderId));
        if (!reminder.getUser().getId().equals(user.getId())) {
            throw new BadRequestException("Unauthorized access to reminder");
        }
        reminder.setStatus(CalendarReminderStatus.CANCELLED);
        calendarReminderRepository.save(reminder);
        log.info("User {} cancelled reminder ID {}", user.getEmail(), reminderId);
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarNotificationPreferenceDto getNotificationPreferences(String userEmail) {
        User user = getUserByEmail(userEmail);
        NotificationPreference pref = notificationPreferenceRepository.findByUserId(user.getId())
                .orElse(null);
        if (pref == null) {
            return CalendarNotificationPreferenceDto.builder()
                    .calendarEventNotificationsEnabled(true)
                    .calendarReminderNotificationsEnabled(true)
                    .calendarReminderLeadTimeMinutes(15)
                    .emailNotificationsEnabled(true)
                    .inAppNotificationsEnabled(true)
                    .build();
        }
        return CalendarNotificationPreferenceDto.builder()
                .calendarEventNotificationsEnabled(pref.isCalendarEventNotificationsEnabled())
                .calendarReminderNotificationsEnabled(pref.isCalendarReminderNotificationsEnabled())
                .calendarReminderLeadTimeMinutes(pref.getCalendarReminderLeadTimeMinutes())
                .emailNotificationsEnabled(pref.isEmailNotificationsEnabled())
                .inAppNotificationsEnabled(pref.isInAppNotificationsEnabled())
                .build();
    }

    @Override
    @Transactional
    public CalendarNotificationPreferenceDto updateNotificationPreferences(String userEmail, UpdateCalendarNotificationPreferenceRequest request) {
        User user = getUserByEmail(userEmail);
        NotificationPreference pref = notificationPreferenceRepository.findByUserId(user.getId())
                .orElseGet(() -> NotificationPreference.builder().user(user).build());

        if (request.getCalendarEventNotificationsEnabled() != null) {
            pref.setCalendarEventNotificationsEnabled(request.getCalendarEventNotificationsEnabled());
        }
        if (request.getCalendarReminderNotificationsEnabled() != null) {
            pref.setCalendarReminderNotificationsEnabled(request.getCalendarReminderNotificationsEnabled());
        }
        if (request.getCalendarReminderLeadTimeMinutes() != null) {
            pref.setCalendarReminderLeadTimeMinutes(request.getCalendarReminderLeadTimeMinutes());
        }
        if (request.getEmailNotificationsEnabled() != null) {
            pref.setEmailNotificationsEnabled(request.getEmailNotificationsEnabled());
        }
        if (request.getInAppNotificationsEnabled() != null) {
            pref.setInAppNotificationsEnabled(request.getInAppNotificationsEnabled());
        }

        NotificationPreference saved = notificationPreferenceRepository.save(pref);
        log.info("Updated calendar notification preferences for user {}", user.getEmail());

        return CalendarNotificationPreferenceDto.builder()
                .calendarEventNotificationsEnabled(saved.isCalendarEventNotificationsEnabled())
                .calendarReminderNotificationsEnabled(saved.isCalendarReminderNotificationsEnabled())
                .calendarReminderLeadTimeMinutes(saved.getCalendarReminderLeadTimeMinutes())
                .emailNotificationsEnabled(saved.isEmailNotificationsEnabled())
                .inAppNotificationsEnabled(saved.isInAppNotificationsEnabled())
                .build();
    }

    private List<User> getEligibleRecipientsForEvent(CalendarEvent event, boolean isReminder) {
        Set<User> recipients = new LinkedHashSet<>();
        // 1. Organizer
        if (event.getCalendar() != null && event.getCalendar().getOwnerUser() != null) {
            recipients.add(event.getCalendar().getOwnerUser());
        }
        // 2. Participants
        List<CalendarParticipant> participants = calendarParticipantRepository.findByEventId(event.getId());
        for (CalendarParticipant p : participants) {
            if (isReminder && p.getStatus() == CalendarParticipantStatus.DECLINED) {
                continue; // Do not send reminders to declined participants
            }
            if (p.getUser() != null) {
                recipients.add(p.getUser());
            } else if (p.getEmail() != null) {
                userRepository.findByEmail(p.getEmail().trim().toLowerCase()).ifPresent(recipients::add);
            }
        }
        return new ArrayList<>(recipients);
    }

    private List<User> getEligibleRecipientsForInterview(Interview interview) {
        Set<User> recipients = new LinkedHashSet<>();
        // 1. Candidate
        if (interview.getApplication() != null && interview.getApplication().getUser() != null) {
            recipients.add(interview.getApplication().getUser());
        }
        // 2. Interviewer
        if (interview.getInterviewer() != null) {
            recipients.add(interview.getInterviewer());
        } else if (interview.getInterviewerEmail() != null) {
            userRepository.findByEmail(interview.getInterviewerEmail().trim().toLowerCase()).ifPresent(recipients::add);
        }
        return new ArrayList<>(recipients);
    }

    private int getUserReminderLeadTime(User user) {
        return notificationPreferenceRepository.findByUserId(user.getId())
                .map(NotificationPreference::getCalendarReminderLeadTimeMinutes)
                .orElse(15);
    }

    private String formatEventTime(LocalDateTime start, LocalDateTime end, String timeZone) {
        if (start == null) return "TBD";
        String startFormatted = start.format(TIME_FORMATTER);
        String zoneStr = (timeZone != null && !timeZone.isBlank()) ? " (" + timeZone + ")" : "";
        return startFormatted + zoneStr;
    }

    private CalendarReminderDto toDto(CalendarReminder reminder) {
        return CalendarReminderDto.builder()
                .id(reminder.getId())
                .eventId(reminder.getEvent() != null ? reminder.getEvent().getId() : null)
                .eventTitle(reminder.getEvent() != null ? reminder.getEvent().getTitle() : null)
                .interviewId(reminder.getInterview() != null ? reminder.getInterview().getId() : null)
                .userId(reminder.getUser().getId())
                .remindAt(reminder.getRemindAt())
                .reminderMinutesBefore(reminder.getReminderMinutesBefore())
                .status(reminder.getStatus())
                .channel(reminder.getChannel())
                .retryCount(reminder.getRetryCount())
                .sentAt(reminder.getSentAt())
                .errorMessage(reminder.getErrorMessage())
                .scheduleVersion(reminder.getScheduleVersion())
                .createdAt(reminder.getCreatedAt())
                .build();
    }

    private String formatMeetingInfo(MeetingMode mode, String meetingUrl, String location, String dialInNumber, String dialInPin) {
        if (mode == null) {
            if (meetingUrl != null && !meetingUrl.isBlank()) {
                return " Join Link: " + meetingUrl;
            } else if (location != null && !location.isBlank()) {
                return " Location: " + location;
            }
            return "";
        }
        switch (mode) {
            case VIDEO:
                if (meetingUrl != null && !meetingUrl.isBlank()) {
                    return " Join Video Meeting: " + meetingUrl;
                }
                return " Mode: Video Call (link pending)";
            case IN_PERSON:
                if (location != null && !location.isBlank()) {
                    return " Location: " + location;
                }
                return " Mode: In-Person";
            case PHONE:
                StringBuilder sb = new StringBuilder(" Mode: Phone");
                if (dialInNumber != null && !dialInNumber.isBlank()) {
                    sb.append(" (Number: ").append(dialInNumber);
                    if (dialInPin != null && !dialInPin.isBlank()) {
                        sb.append(", PIN: ").append(dialInPin);
                    }
                    sb.append(")");
                }
                return sb.toString();
            case OTHER:
            default:
                if (location != null && !location.isBlank()) {
                    return " Location/Details: " + location;
                }
                return "";
        }
    }
}
