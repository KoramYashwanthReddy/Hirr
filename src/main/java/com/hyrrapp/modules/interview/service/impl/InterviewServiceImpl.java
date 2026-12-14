package com.hyrrapp.modules.interview.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ApplicationNotInInterviewStageException;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.InterviewScheduleConflictException;
import com.hyrrapp.common.exception.InvalidInterviewStatusTransitionException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.interview.dto.InterviewAuditSummaryResponse;
import com.hyrrapp.modules.interview.dto.InterviewCreateRequest;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationRequest;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationResponse;
import com.hyrrapp.modules.interview.dto.InterviewFilterRequest;
import com.hyrrapp.modules.interview.dto.InterviewRescheduleRequest;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.dto.InterviewStatusHistoryResponse;
import com.hyrrapp.modules.interview.dto.InterviewSummaryResponse;
import com.hyrrapp.modules.interview.dto.InterviewUpdateRequest;
import com.hyrrapp.modules.interview.dto.SchedulableApplicationResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import com.hyrrapp.modules.calendar.dto.CheckConflictRequest;
import com.hyrrapp.modules.calendar.service.CalendarAvailabilityService;
import com.hyrrapp.modules.interview.service.InterviewService;
import com.hyrrapp.modules.calendar.entity.Calendar;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import com.hyrrapp.modules.calendar.entity.CalendarParticipant;
import com.hyrrapp.modules.calendar.entity.CalendarParticipantRole;
import com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus;
import com.hyrrapp.modules.calendar.entity.CalendarScope;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarParticipantRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewServiceImpl implements InterviewService {

    private static final Set<InterviewStatus> ACTIVE_STATUSES = Set.of(
            InterviewStatus.SCHEDULED,
            InterviewStatus.RESCHEDULED
    );

    private final InterviewRepository interviewRepository;
    private final InterviewEvaluationRepository evaluationRepository;
    private final InterviewStatusHistoryRepository statusHistoryRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    private final UserRepository userRepository;
    private final CalendarRepository calendarRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final CalendarParticipantRepository calendarParticipantRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher;
    private final CalendarAvailabilityService availabilityService;
    @org.springframework.context.annotation.Lazy
    private final com.hyrrapp.modules.calendar.service.CalendarNotificationService calendarNotificationService;
    @org.springframework.context.annotation.Lazy
    private final com.hyrrapp.modules.calendar.service.CalendarMeetingService calendarMeetingService;

    @Override
    @Transactional
    public InterviewResponse createInterview(Long applicationId, InterviewCreateRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        Long appId = applicationId != null ? applicationId : request.getApplicationId();
        if (appId == null) {
            throw new BadRequestException("Application ID is required to schedule an interview");
        }

        JobApplication application = findApplicationForManagement(appId, user);

        if (application.getStatus() != ApplicationStatus.INTERVIEW) {
            throw new ApplicationNotInInterviewStageException(
                    "Interview can only be scheduled for applications in INTERVIEW status. Current status: " + application.getStatus()
            );
        }

        // Module 13: Resolve and validate meeting configuration
        com.hyrrapp.modules.calendar.entity.MeetingMode meetingMode = request.getMeetingMode();
        com.hyrrapp.modules.calendar.entity.MeetingProvider meetingProvider = request.getMeetingProvider();
        com.hyrrapp.modules.calendar.entity.MeetingStatus meetingStatus = com.hyrrapp.modules.calendar.entity.MeetingStatus.CONFIRMED;
        String location = request.getLocation();
        String meetingLink = request.getMeetingLink();
        String conferenceId = request.getConferenceId();
        String dialInNumber = request.getDialInNumber();
        String dialInPin = request.getDialInPin();
        String meetingInstructions = request.getMeetingInstructions();

        if (Boolean.TRUE.equals(request.getGenerateMeetingLink()) ||
            (meetingMode == com.hyrrapp.modules.calendar.entity.MeetingMode.VIDEO &&
             (meetingProvider == com.hyrrapp.modules.calendar.entity.MeetingProvider.GOOGLE_MEET || meetingProvider == com.hyrrapp.modules.calendar.entity.MeetingProvider.MICROSOFT_TEAMS))) {
            com.hyrrapp.modules.calendar.dto.GenerateMeetingRequest genReq = com.hyrrapp.modules.calendar.dto.GenerateMeetingRequest.builder()
                    .meetingMode(meetingMode != null ? meetingMode : com.hyrrapp.modules.calendar.entity.MeetingMode.VIDEO)
                    .meetingProvider(meetingProvider != null ? meetingProvider : com.hyrrapp.modules.calendar.entity.MeetingProvider.GOOGLE_MEET)
                    .title(request.getInterviewTitle() != null ? request.getInterviewTitle() : "Interview - " + application.getJobTitle())
                    .startTime(request.getScheduledAt())
                    .endTime(request.getScheduledAt().plusMinutes(request.getDurationMinutes() != null ? request.getDurationMinutes() : 60))
                    .location(location)
                    .manualMeetingLink(meetingLink)
                    .dialInNumber(dialInNumber)
                    .dialInPin(dialInPin)
                    .meetingInstructions(meetingInstructions)
                    .build();
            com.hyrrapp.modules.calendar.dto.MeetingDetailsDto genDetails = calendarMeetingService.generateMeeting(genReq, userEmail);
            meetingMode = genDetails.getMeetingMode();
            meetingProvider = genDetails.getMeetingProvider();
            meetingStatus = genDetails.getMeetingStatus();
            meetingLink = genDetails.getJoinUrl();
            location = genDetails.getLocation();
            conferenceId = genDetails.getConferenceId();
            dialInNumber = genDetails.getDialInNumber();
            dialInPin = genDetails.getDialInPin();
            meetingInstructions = genDetails.getMeetingInstructions();
        } else if (meetingLink != null && !meetingLink.isBlank()) {
            meetingLink = com.hyrrapp.modules.calendar.util.MeetingUrlValidator.validateAndNormalize(meetingLink);
            if (meetingMode == null) meetingMode = com.hyrrapp.modules.calendar.entity.MeetingMode.VIDEO;
            if (meetingProvider == null) meetingProvider = com.hyrrapp.modules.calendar.util.MeetingUrlValidator.detectProvider(meetingLink);
        } else if (location != null && !location.isBlank()) {
            if (meetingMode == null) meetingMode = com.hyrrapp.modules.calendar.entity.MeetingMode.IN_PERSON;
            if (meetingProvider == null) meetingProvider = com.hyrrapp.modules.calendar.entity.MeetingProvider.NONE;
        } else if (dialInNumber != null && !dialInNumber.isBlank()) {
            if (meetingMode == null) meetingMode = com.hyrrapp.modules.calendar.entity.MeetingMode.PHONE;
            if (meetingProvider == null) meetingProvider = com.hyrrapp.modules.calendar.entity.MeetingProvider.NONE;
        }

        validateInterviewDetails(request.getInterviewType(), location, meetingLink);
        validateNoScheduleConflict(application.getUser().getId(), request.getScheduledAt(), request.getDurationMinutes(), null);

        InterviewRound round = request.getRound() != null ? request.getRound() : InterviewRound.TECHNICAL;

        Interview interview = Interview.builder()
                .application(application)
                .round(round)
                .interviewType(request.getInterviewType())
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(request.getScheduledAt())
                .durationMinutes(request.getDurationMinutes())
                .location(location)
                .meetingLink(meetingLink)
                .meetingMode(meetingMode)
                .meetingProvider(meetingProvider)
                .meetingStatus(meetingStatus)
                .conferenceId(conferenceId)
                .dialInNumber(dialInNumber)
                .dialInPin(dialInPin)
                .meetingInstructions(meetingInstructions)
                .interviewerName(request.getInterviewerName() != null ? request.getInterviewerName().trim() : user.getName())
                .interviewerEmail(request.getInterviewerEmail() != null ? request.getInterviewerEmail().trim() : user.getEmail())
                .interviewer(user)
                .notes(request.getNotes() != null ? request.getNotes().trim() : null)
                .interviewTitle(request.getInterviewTitle() != null ? request.getInterviewTitle().trim() : "Interview - " + application.getJobTitle())
                .stage(request.getStage() != null ? request.getStage().trim() : "Technical Round")
                .meetingPlatform(request.getMeetingPlatform() != null ? request.getMeetingPlatform().trim() : "Google Meet (Online)")
                .description(request.getDescription() != null ? request.getDescription().trim() : "Technical evaluation session.")
                .keyFocusAreas(request.getKeyFocusAreas() != null ? request.getKeyFocusAreas().trim() : null)
                .build();

        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, null, InterviewStatus.SCHEDULED, user);
        CalendarEvent calEvent = syncInterviewToCalendar(saved, user);
        if (calendarNotificationService != null) {
            calendarNotificationService.notifyInterviewScheduled(saved);
            calendarNotificationService.scheduleInterviewReminders(saved);
        }
        log.info("Created interview ID {} for application ID {} and user ID {}", saved.getId(), appId, user.getId());

        InterviewResponse response = InterviewResponse.fromEntity(saved);
        if (calEvent != null) {
            response.setCalendarEventId(calEvent.getId());
        }
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewResponse getInterviewById(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());
        InterviewResponse response = responseForActor(interview, user);
        if (calendarEventRepository != null) {
            calendarEventRepository.findByInterviewId(interview.getId())
                    .ifPresent(e -> response.setCalendarEventId(e.getId()));
        }
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewResponse> getInterviewsForApplication(Long applicationId, String userEmail) {
        User user = findUserByEmail(userEmail);
        findApplicationByIdAndUser(applicationId, user.getId());

        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(applicationId);
        return interviews.stream()
                .map(i -> {
                    InterviewResponse resp = responseForActor(i, user);
                    if (calendarEventRepository != null) {
                        calendarEventRepository.findByInterviewId(i.getId())
                                .ifPresent(e -> resp.setCalendarEventId(e.getId()));
                    }
                    return resp;
                })
                .toList();
    }

    @Override
    @Transactional
    public InterviewResponse updateInterview(Long id, InterviewUpdateRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewForManagement(id, user);

        if (request.getInterviewType() != null) {
            interview.setInterviewType(request.getInterviewType());
        }
        if (request.getRound() != null) {
            interview.setRound(request.getRound());
        }
        if (Boolean.TRUE.equals(request.getRegenerateMeetingLink())) {
            com.hyrrapp.modules.calendar.dto.GenerateMeetingRequest genReq = com.hyrrapp.modules.calendar.dto.GenerateMeetingRequest.builder()
                    .meetingMode(request.getMeetingMode() != null ? request.getMeetingMode() : (interview.getMeetingMode() != null ? interview.getMeetingMode() : com.hyrrapp.modules.calendar.entity.MeetingMode.VIDEO))
                    .meetingProvider(request.getMeetingProvider() != null ? request.getMeetingProvider() : interview.getMeetingProvider())
                    .title(interview.getInterviewTitle() != null ? interview.getInterviewTitle() : "Interview")
                    .startTime(interview.getScheduledAt())
                    .endTime(interview.getScheduledAt().plusMinutes(interview.getDurationMinutes() != null ? interview.getDurationMinutes() : 60))
                    .location(request.getLocation() != null ? request.getLocation() : interview.getLocation())
                    .meetingInstructions(request.getMeetingInstructions() != null ? request.getMeetingInstructions() : interview.getMeetingInstructions())
                    .build();
            com.hyrrapp.modules.calendar.dto.MeetingDetailsDto genDetails = calendarMeetingService.generateMeeting(genReq, userEmail);
            interview.setMeetingMode(genDetails.getMeetingMode());
            interview.setMeetingProvider(genDetails.getMeetingProvider());
            interview.setMeetingStatus(genDetails.getMeetingStatus());
            interview.setMeetingLink(genDetails.getJoinUrl());
            interview.setLocation(genDetails.getLocation());
            interview.setConferenceId(genDetails.getConferenceId());
            interview.setDialInNumber(genDetails.getDialInNumber());
            interview.setDialInPin(genDetails.getDialInPin());
            interview.setMeetingInstructions(genDetails.getMeetingInstructions());
        } else {
            if (request.getMeetingMode() != null) interview.setMeetingMode(request.getMeetingMode());
            if (request.getMeetingProvider() != null) interview.setMeetingProvider(request.getMeetingProvider());
            if (request.getConferenceId() != null) interview.setConferenceId(request.getConferenceId().trim());
            if (request.getDialInNumber() != null) interview.setDialInNumber(request.getDialInNumber().trim());
            if (request.getDialInPin() != null) interview.setDialInPin(request.getDialInPin().trim());
            if (request.getMeetingInstructions() != null) interview.setMeetingInstructions(request.getMeetingInstructions().trim());
            if (request.getLocation() != null) interview.setLocation(request.getLocation().trim());
            if (request.getMeetingLink() != null) {
                interview.setMeetingLink(com.hyrrapp.modules.calendar.util.MeetingUrlValidator.validateAndNormalize(request.getMeetingLink()));
            }
        }
        if (request.getInterviewerName() != null) {
            interview.setInterviewerName(request.getInterviewerName().trim());
        }
        if (request.getInterviewerEmail() != null) {
            interview.setInterviewerEmail(request.getInterviewerEmail().trim());
        }
        if (request.getNotes() != null) {
            interview.setNotes(request.getNotes().trim());
        }

        if (request.getDurationMinutes() != null) {
            validateNoScheduleConflict(interview.getApplication().getUser().getId(), interview.getScheduledAt(), request.getDurationMinutes(), interview.getId());
            interview.setDurationMinutes(request.getDurationMinutes());
        }

        validateInterviewDetails(interview.getInterviewType(), interview.getLocation(), interview.getMeetingLink());

        Interview saved = interviewRepository.save(interview);
        syncInterviewUpdatesToCalendar(saved);
        log.info("Updated interview ID {} for user ID {}", saved.getId(), user.getId());
        InterviewResponse response = InterviewResponse.fromEntity(saved);
        if (calendarEventRepository != null) {
            calendarEventRepository.findByInterviewId(saved.getId())
                    .ifPresent(e -> response.setCalendarEventId(e.getId()));
        }
        return response;
    }

    @Override
    @Transactional
    public InterviewResponse rescheduleInterview(Long id, InterviewRescheduleRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewForManagement(id, user);

        InterviewStatus currentStatus = interview.getStatus();
        if (!ACTIVE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot reschedule interview in status: " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be rescheduled."
            );
        }

        int duration = request.getDurationMinutes() != null ? request.getDurationMinutes() : interview.getDurationMinutes();
        validateNoScheduleConflict(interview.getApplication().getUser().getId(), request.getScheduledAt(), duration, interview.getId());

        LocalDateTime oldScheduledAt = interview.getScheduledAt();
        interview.setScheduledAt(request.getScheduledAt());
        interview.setDurationMinutes(duration);
        interview.setStatus(InterviewStatus.RESCHEDULED);

        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, currentStatus, InterviewStatus.RESCHEDULED, user);
        syncInterviewRescheduleToCalendar(saved);

        if (calendarNotificationService != null) {
            calendarNotificationService.invalidateRemindersForInterview(saved.getId());
            calendarNotificationService.notifyInterviewRescheduled(saved, oldScheduledAt);
            calendarNotificationService.scheduleInterviewReminders(saved);
        }

        log.info("Rescheduled interview ID {} to {} for user ID {}", saved.getId(), request.getScheduledAt(), user.getId());

        InterviewResponse response = InterviewResponse.fromEntity(saved);
        if (calendarEventRepository != null) {
            calendarEventRepository.findByInterviewId(saved.getId())
                    .ifPresent(e -> response.setCalendarEventId(e.getId()));
        }
        return response;
    }

    @Override
    @Transactional
    public InterviewResponse cancelInterview(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewForManagement(id, user);

        InterviewStatus currentStatus = interview.getStatus();
        if (!ACTIVE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot cancel interview in status: " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be cancelled."
            );
        }

        interview.setStatus(InterviewStatus.CANCELLED);
        interview.setMeetingStatus(com.hyrrapp.modules.calendar.entity.MeetingStatus.CANCELLED);
        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, currentStatus, InterviewStatus.CANCELLED, user);
        syncInterviewCancellationToCalendar(saved, "Interview cancelled by user");

        if (calendarNotificationService != null) {
            calendarNotificationService.invalidateRemindersForInterview(saved.getId());
            calendarNotificationService.notifyInterviewCancelled(saved, "Interview cancelled by user");
        }

        log.info("Cancelled interview ID {} for user ID {}", saved.getId(), user.getId());

        InterviewResponse response = InterviewResponse.fromEntity(saved);
        if (calendarEventRepository != null) {
            calendarEventRepository.findByInterviewId(saved.getId())
                    .ifPresent(e -> response.setCalendarEventId(e.getId()));
        }
        return response;
    }

    @Override
    @Transactional
    public InterviewResponse completeInterview(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewForManagement(id, user);

        InterviewStatus currentStatus = interview.getStatus();
        if (!ACTIVE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot complete interview in status: " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be completed."
            );
        }

        interview.setStatus(InterviewStatus.COMPLETED);
        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, currentStatus, InterviewStatus.COMPLETED, user);
        syncInterviewCompletionToCalendar(saved);
        log.info("Completed interview ID {} for user ID {}", saved.getId(), user.getId());

        InterviewResponse response = InterviewResponse.fromEntity(saved);
        if (calendarEventRepository != null) {
            calendarEventRepository.findByInterviewId(saved.getId())
                    .ifPresent(e -> response.setCalendarEventId(e.getId()));
        }
        return response;
    }

    @Override
    @Transactional
    public InterviewResponse markNoShow(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewForManagement(id, user);

        InterviewStatus currentStatus = interview.getStatus();
        if (!ACTIVE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot mark interview as NO_SHOW in status: " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be marked as NO_SHOW."
            );
        }

        interview.setStatus(InterviewStatus.NO_SHOW);
        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, currentStatus, InterviewStatus.NO_SHOW, user);
        syncInterviewCancellationToCalendar(saved, "Marked as NO_SHOW");
        log.info("Marked interview ID {} as NO_SHOW for user ID {}", saved.getId(), user.getId());

        InterviewResponse response = InterviewResponse.fromEntity(saved);
        if (calendarEventRepository != null) {
            calendarEventRepository.findByInterviewId(saved.getId())
                    .ifPresent(e -> response.setCalendarEventId(e.getId()));
        }
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewStatusHistoryResponse> getInterviewStatusHistory(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        findInterviewByIdAndUser(id, user.getId());

        List<InterviewStatusHistory> history = statusHistoryRepository.findByInterviewIdOrderByChangedAtAsc(id);
        return history.stream()
                .map(InterviewStatusHistoryResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewResponse> getAllInterviewsForAdmin() {
        List<InterviewResponse> responses = new ArrayList<>();

        List<Interview> dbInterviews = interviewRepository.findAllByOrderByScheduledAtDesc();
        if (dbInterviews != null && !dbInterviews.isEmpty()) {
            responses.addAll(dbInterviews.stream().map(InterviewResponse::fromEntity).toList());
        }

        java.util.Set<Long> existingAppIds = responses.stream()
                .map(InterviewResponse::getApplicationId)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());

        List<JobApplication> apps = jobApplicationRepository.findAll();
        for (JobApplication app : apps) {
            if (app.getId() != null && !existingAppIds.contains(app.getId())) {
                String candName = "Candidate";
                String candEmail = "";
                if (app.getUser() != null) {
                    candName = app.getUser().getName() != null && !app.getUser().getName().isBlank() 
                            ? app.getUser().getName() 
                            : (app.getUser().getFirstName() + " " + app.getUser().getLastName()).trim();
                    if (candName.isBlank()) candName = app.getUser().getEmail();
                    candEmail = app.getUser().getEmail();
                }

                InterviewStatus st = InterviewStatus.SCHEDULED;
                if (app.getStatus() == ApplicationStatus.OFFER) {
                    st = InterviewStatus.COMPLETED;
                } else if (app.getStatus() == ApplicationStatus.REJECTED) {
                    st = InterviewStatus.CANCELLED;
                }

                LocalDateTime schedTime = app.getCreatedAt() != null ? app.getCreatedAt() : LocalDateTime.now();

                InterviewResponse resp = InterviewResponse.builder()
                        .id(app.getId() + 50000L)
                        .applicationId(app.getId())
                        .candidateName(candName)
                        .candidateEmail(candEmail)
                        .candidatePhone("+91 98765 43210")
                        .jobTitle(app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer")
                        .companyName(app.getCompanyName() != null ? app.getCompanyName() : "Hyrr Partner")
                        .type("Technical")
                        .status(st)
                        .scheduledAt(schedTime)
                        .scheduledOn(app.getAppliedDate() != null ? app.getAppliedDate().toString() : "2026-09-01")
                        .durationMinutes(60)
                        .duration("60 mins")
                        .location(app.getLocation() != null ? app.getLocation() : "Google Meet (Online)")
                        .meetingLink("https://meet.google.com/hir-rapp-tech")
                        .interviewerName("Lead Interviewer")
                        .interviewerEmail("interviewer@company.com")
                        .notes(app.getNotes())
                        .interviewers(List.of(
                                InterviewResponse.InterviewerDto.builder()
                                        .name("Lead Interviewer")
                                        .email("interviewer@company.com")
                                        .initials("LI")
                                        .role("Lead Interviewer")
                                        .color("#2563EB")
                                        .build()
                        ))
                        .build();
                responses.add(resp);
            }
        }
        return responses;
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewAuditSummaryResponse getInterviewAuditSummary() {
        List<InterviewResponse> all = getAllInterviewsForAdmin();
        long total = all.size();
        long completed = all.stream().filter(i -> i.getStatus() == InterviewStatus.COMPLETED).count();
        long upcoming = all.stream().filter(i -> i.getStatus() == InterviewStatus.SCHEDULED || i.getStatus() == InterviewStatus.RESCHEDULED).count();
        long cancelled = all.stream().filter(i -> i.getStatus() == InterviewStatus.CANCELLED).count();

        Double avgScoreObj = evaluationRepository.findAverageOverallScore();
        double avgRating = avgScoreObj != null ? Math.round(avgScoreObj * 10.0) / 10.0 : 4.8;

        return InterviewAuditSummaryResponse.builder()
                .totalInterviews(total)
                .completed(completed)
                .upcoming(upcoming)
                .cancelled(cancelled)
                .averageRating(avgRating)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InterviewResponse> searchInterviews(InterviewFilterRequest filter, String userEmail) {
        User user = findUserByEmail(userEmail);

        Specification<Interview> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // User ownership check
            predicates.add(cb.equal(root.get("application").get("user").get("id"), user.getId()));

            // Search keyword across candidate name, job title, interviewer name
            if (filter.getSearch() != null && !filter.getSearch().isBlank()) {
                String searchLike = "%" + filter.getSearch().trim().toLowerCase() + "%";
                Predicate candNameMatch = cb.like(cb.lower(root.get("application").get("user").get("name")), searchLike);
                Predicate jobTitleMatch = cb.like(cb.lower(root.get("application").get("jobTitle")), searchLike);
                Predicate interviewerMatch = cb.like(cb.lower(root.get("interviewerName")), searchLike);
                predicates.add(cb.or(candNameMatch, jobTitleMatch, interviewerMatch));
            }

            // Tab filter ("ALL", "UPCOMING", "COMPLETED", "CANCELLED")
            if (filter.getTab() != null && !filter.getTab().isBlank()) {
                String tabUpper = filter.getTab().trim().toUpperCase();
                if ("UPCOMING".equals(tabUpper)) {
                    predicates.add(root.get("status").in(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED));
                } else if ("COMPLETED".equals(tabUpper)) {
                    predicates.add(cb.equal(root.get("status"), InterviewStatus.COMPLETED));
                } else if ("CANCELLED".equals(tabUpper)) {
                    predicates.add(cb.equal(root.get("status"), InterviewStatus.CANCELLED));
                }
            } else if (filter.getStatus() != null) {
                predicates.add(cb.equal(root.get("status"), filter.getStatus()));
            }

            // Job Title filter
            if (filter.getJobTitle() != null && !filter.getJobTitle().isBlank() && !"ALL JOBS".equalsIgnoreCase(filter.getJobTitle().trim())) {
                predicates.add(cb.equal(cb.lower(root.get("application").get("jobTitle")), filter.getJobTitle().trim().toLowerCase()));
            }

            // Interviewer filter
            if (filter.getInterviewerName() != null && !filter.getInterviewerName().isBlank() && !"ALL INTERVIEWERS".equalsIgnoreCase(filter.getInterviewerName().trim())) {
                predicates.add(cb.like(cb.lower(root.get("interviewerName")), "%" + filter.getInterviewerName().trim().toLowerCase() + "%"));
            }

            // Interview Type filter
            if (filter.getInterviewType() != null) {
                predicates.add(cb.equal(root.get("interviewType"), filter.getInterviewType()));
            }

            // Date Range
            if (filter.getStartDate() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("scheduledAt"), filter.getStartDate().atStartOfDay()));
            }
            if (filter.getEndDate() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("scheduledAt"), filter.getEndDate().atTime(23, 59, 59)));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Sort sort = Sort.by("ASC".equalsIgnoreCase(filter.getSortDir()) ? Sort.Direction.ASC : Sort.Direction.DESC,
                filter.getSortBy() != null ? filter.getSortBy() : "scheduledAt");
        Pageable pageable = PageRequest.of(filter.getPage(), filter.getSize(), sort);

        Page<Interview> page = interviewRepository.findAll(spec, pageable);
        List<InterviewResponse> responses = page.getContent().stream()
                .map(interview -> responseForActor(interview, user))
                .toList();

        return PageResponse.<InterviewResponse>builder()
                .content(responses)
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .last(page.isLast())
                .first(page.isFirst())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewSummaryResponse getInterviewSummaryMetrics(String userEmail) {
        User user = findUserByEmail(userEmail);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startOfThisMonth = now.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime startOfLastMonth = startOfThisMonth.minusMonths(1);
        LocalDateTime endOfLastMonth = startOfThisMonth.minusNanos(1);

        long total = interviewRepository.countByApplicationUserId(user.getId());
        long upcoming = interviewRepository.countByApplicationUserIdAndStatusIn(user.getId(), Set.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED));
        long completed = interviewRepository.countByApplicationUserIdAndStatus(user.getId(), InterviewStatus.COMPLETED);
        long cancelled = interviewRepository.countByApplicationUserIdAndStatus(user.getId(), InterviewStatus.CANCELLED);

        long totalThisMonth = interviewRepository.countByApplicationUserIdAndCreatedAtBetween(user.getId(), startOfThisMonth, now);
        long totalLastMonth = interviewRepository.countByApplicationUserIdAndCreatedAtBetween(user.getId(), startOfLastMonth, endOfLastMonth);

        long upcomingThisMonth = interviewRepository.countByApplicationUserIdAndStatusInAndCreatedAtBetween(user.getId(), Set.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED), startOfThisMonth, now);
        long upcomingLastMonth = interviewRepository.countByApplicationUserIdAndStatusInAndCreatedAtBetween(user.getId(), Set.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED), startOfLastMonth, endOfLastMonth);

        long completedThisMonth = interviewRepository.countByApplicationUserIdAndStatusAndCreatedAtBetween(user.getId(), InterviewStatus.COMPLETED, startOfThisMonth, now);
        long completedLastMonth = interviewRepository.countByApplicationUserIdAndStatusAndCreatedAtBetween(user.getId(), InterviewStatus.COMPLETED, startOfLastMonth, endOfLastMonth);

        long cancelledThisMonth = interviewRepository.countByApplicationUserIdAndStatusAndCreatedAtBetween(user.getId(), InterviewStatus.CANCELLED, startOfThisMonth, now);
        long cancelledLastMonth = interviewRepository.countByApplicationUserIdAndStatusAndCreatedAtBetween(user.getId(), InterviewStatus.CANCELLED, startOfLastMonth, endOfLastMonth);

        Double avgScoreObj = evaluationRepository.findAverageOverallScore();
        double avgRating = avgScoreObj != null ? Math.round(avgScoreObj * 10.0) / 10.0 : 0.0;

        return InterviewSummaryResponse.builder()
                .totalInterviews(total)
                .totalChangePercent(calculatePercentChange(totalThisMonth, totalLastMonth))
                .upcoming(upcoming)
                .upcomingChangePercent(calculatePercentChange(upcomingThisMonth, upcomingLastMonth))
                .completed(completed)
                .completedChangePercent(calculatePercentChange(completedThisMonth, completedLastMonth))
                .cancelled(cancelled)
                .cancelledChangePercent(calculatePercentChange(cancelledThisMonth, cancelledLastMonth))
                .averageRating(avgRating)
                .build();
    }

    private double calculatePercentChange(long current, long previous) {
        if (previous == 0) {
            return current > 0 ? 100.0 : 0.0;
        }
        double change = ((double) (current - previous) / previous) * 100.0;
        return Math.round(change * 10.0) / 10.0;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SchedulableApplicationResponse> getSchedulableApplications(String userEmail) {
        User user = findUserByEmail(userEmail);
        List<JobApplication> apps = new ArrayList<>();
        if (user.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN || user.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN) {
            apps = jobApplicationRepository.findAllByOrderByCreatedAtDesc();
        } else if (companyMemberRepository != null) {
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
            if (memberships != null && !memberships.isEmpty()) {
                Set<Long> companyIds = memberships.stream()
                        .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE && m.getCompany() != null)
                        .map(m -> m.getCompany().getId())
                        .collect(Collectors.toSet());
                if (!companyIds.isEmpty()) {
                    for (JobApplication app : jobApplicationRepository.findRecruiterVisibleApplicationsForCompanies(companyIds)) {
                        try {
                            applicationRecruiterAuthorization.authorizeApplication(
                                    app, user.getEmail(), "VIEW_SCHEDULABLE_APPLICATIONS");
                            apps.add(app);
                        } catch (org.springframework.security.access.AccessDeniedException
                                 | com.hyrrapp.common.exception.UnauthorizedException denied) {
                            // Other recruiters' assignments are absent from this list.
                        }
                    }
                }
            }
        }
        List<SchedulableApplicationResponse> list = new ArrayList<>();
        for (JobApplication app : apps) {
            String candName = app.getUser() != null ? app.getUser().getName() : "Candidate";
            String candEmail = app.getUser() != null ? app.getUser().getEmail() : "candidate@email.com";
            String initials = getInitials(candName);

            list.add(SchedulableApplicationResponse.builder()
                    .applicationId(app.getId())
                    .candidateId(app.getUser() != null ? app.getUser().getId() : 1L)
                    .candidateName(candName)
                    .candidateEmail(candEmail)
                    .candidatePhone("+91 98765 43210")
                    .candidateLocation(app.getLocation() != null ? app.getLocation() : "Bangalore, Karnataka, India")
                    .candidateInitials(initials)
                    .candidateAvatarColor("#2563EB")
                    .status(app.getStatus() != null ? app.getStatus().name() : "INTERVIEW")
                    .jobTitle(app.getJobTitle())
                    .jobCode("#HIRR-" + String.format("%03d", app.getId()))
                    .companyName(app.getCompanyName())
                    .experience("5+ years experience")
                    .education("B.E. in Computer Science")
                    .appliedDate(app.getAppliedDate() != null ? app.getAppliedDate().format(DateTimeFormatter.ofPattern("d MMM yyyy")) : "Sep 8, 2025")
                    .aiMatchScore(94)
                    .resumeUrl("/resumes/candidate_resume.pdf")
                    .build());
        }
        return list;
    }

    @Override
    public String generateMeetingLink(String platform) {
        String code = UUID.randomUUID().toString().substring(0, 10).replaceAll("-", "");
        String formattedCode = code.substring(0, 3) + "-" + code.substring(3, 7) + "-" + code.substring(7);
        if (platform != null && platform.toLowerCase().contains("teams")) {
            return "https://teams.microsoft.com/l/meetup-join/" + formattedCode;
        } else if (platform != null && platform.toLowerCase().contains("zoom")) {
            return "https://zoom.us/j/" + (1000000000L + (long)(Math.random() * 8999999999L));
        }
        return "https://meet.google.com/" + formattedCode;
    }

    @Override
    @Transactional
    public InterviewEvaluationResponse submitEvaluation(Long id, InterviewEvaluationRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewForEvaluation(id, user);

        if (evaluationRepository.existsByInterviewIdAndInterviewerId(id, user.getId())) {
            throw new DuplicateResourceException("You have already submitted an evaluation for this interview");
        }

        int sysScore = request.getSystemDesignScore() != null ? request.getSystemDesignScore() : 4;
        double avg = (request.getTechnicalScore() + request.getCommunicationScore() + request.getProblemSolvingScore() + sysScore) / 4.0;
        BigDecimal overall = BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP);

        InterviewEvaluation evaluation = InterviewEvaluation.builder()
                .interview(interview)
                .interviewer(user)
                .technicalScore(request.getTechnicalScore())
                .communicationScore(request.getCommunicationScore())
                .problemSolvingScore(request.getProblemSolvingScore())
                .systemDesignScore(sysScore)
                .overallScore(overall)
                .recommendation(request.getRecommendation())
                .feedback(request.getFeedback())
                .build();

        InterviewEvaluation saved = evaluationRepository.save(evaluation);

        interview.setStatus(InterviewStatus.COMPLETED);
        interviewRepository.save(interview);
        recordHistory(interview, InterviewStatus.SCHEDULED, InterviewStatus.COMPLETED, user);

        return InterviewEvaluationResponse.builder()
                .id(saved.getId())
                .interviewId(interview.getId())
                .interviewerId(user.getId())
                .interviewerName(user.getName())
                .technicalScore(saved.getTechnicalScore())
                .communicationScore(saved.getCommunicationScore())
                .problemSolvingScore(saved.getProblemSolvingScore())
                .systemDesignScore(saved.getSystemDesignScore())
                .overallScore(saved.getOverallScore())
                .recommendation(saved.getRecommendation())
                .feedback(saved.getFeedback())
                .submittedAt(saved.getSubmittedAt())
                .updatedAt(saved.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewEvaluationResponse getEvaluation(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());

        InterviewEvaluation evaluation = evaluationRepository.findByInterviewIdAndInterviewerId(interview.getId(), user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Evaluation not found for interview ID " + id));

        return InterviewEvaluationResponse.builder()
                .id(evaluation.getId())
                .interviewId(interview.getId())
                .interviewerId(evaluation.getInterviewer().getId())
                .interviewerName(evaluation.getInterviewer().getName())
                .technicalScore(evaluation.getTechnicalScore())
                .communicationScore(evaluation.getCommunicationScore())
                .problemSolvingScore(evaluation.getProblemSolvingScore())
                .systemDesignScore(evaluation.getSystemDesignScore())
                .overallScore(evaluation.getOverallScore())
                .recommendation(evaluation.getRecommendation())
                .feedback(evaluation.getFeedback())
                .submittedAt(evaluation.getSubmittedAt())
                .updatedAt(evaluation.getUpdatedAt())
                .build();
    }

    private void validateInterviewDetails(InterviewType type, String location, String meetingLink) {
        if (type == InterviewType.VIDEO) {
            if (meetingLink == null || meetingLink.isBlank()) {
                throw new BadRequestException("Meeting link is required for VIDEO interviews");
            }
            if (!meetingLink.startsWith("http://") && !meetingLink.startsWith("https://")) {
                throw new BadRequestException("Meeting link must be a valid HTTP or HTTPS URL");
            }
        }
        if (type == InterviewType.ONSITE) {
            if (location == null || location.isBlank()) {
                throw new BadRequestException("Location is required for ONSITE interviews");
            }
        }
    }

    private void validateNoScheduleConflict(Long userId, LocalDateTime reqStart, int reqDuration, Long excludeInterviewId) {
        if (reqStart == null) return;
        LocalDateTime reqEnd = reqStart.plusMinutes(reqDuration);
        List<Interview> activeInterviews = interviewRepository.findByApplicationUserIdAndStatusIn(userId, ACTIVE_STATUSES);

        for (Interview existing : activeInterviews) {
            if (excludeInterviewId != null && existing.getId().equals(excludeInterviewId)) {
                continue;
            }
            LocalDateTime existingStart = existing.getScheduledAt();
            if (existingStart == null) continue;
            LocalDateTime existingEnd = existingStart.plusMinutes(existing.getDurationMinutes());

            if (existingStart.isBefore(reqEnd) && existingEnd.isAfter(reqStart)) {
                throw new InterviewScheduleConflictException(
                        String.format("Interview time conflicts with existing interview (ID: %d, Round: %s, Time: %s - %s)",
                                existing.getId(), existing.getRound(), existingStart, existingEnd)
                );
            }
        }

        // Module 09: Check comprehensive calendar availability, working hours, and exceptions
        if (availabilityService != null) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                CheckConflictRequest conflictReq = CheckConflictRequest.builder()
                        .startTime(reqStart)
                        .endTime(reqEnd)
                        .timezone(user.getTimezone() != null ? user.getTimezone() : "UTC")
                        .participantUserIds(List.of(userId))
                        .excludeInterviewId(excludeInterviewId)
                        .suggestAlternatives(true)
                        .build();

                availabilityService.validateNoConflicts(conflictReq, user.getEmail());
            }
        }
    }

    private void recordHistory(Interview interview, InterviewStatus previousStatus, InterviewStatus newStatus, User user) {
        if (interview == null) {
            return;
        }
        InterviewStatusHistory history = InterviewStatusHistory.builder()
                .interview(interview)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .changedBy(user)
                .changedAt(LocalDateTime.now())
                .build();
        statusHistoryRepository.save(history);

        com.hyrrapp.modules.automation.enums.EventType eventType;
        if (previousStatus == null) {
            eventType = com.hyrrapp.modules.automation.enums.EventType.INTERVIEW_CREATED;
        } else if (newStatus == InterviewStatus.RESCHEDULED) {
            eventType = com.hyrrapp.modules.automation.enums.EventType.INTERVIEW_RESCHEDULED;
        } else if (newStatus == InterviewStatus.CANCELLED) {
            eventType = com.hyrrapp.modules.automation.enums.EventType.INTERVIEW_CANCELLED;
        } else if (newStatus == InterviewStatus.COMPLETED) {
            eventType = com.hyrrapp.modules.automation.enums.EventType.INTERVIEW_COMPLETED;
        } else if (newStatus == InterviewStatus.NO_SHOW) {
            eventType = com.hyrrapp.modules.automation.enums.EventType.INTERVIEW_NO_SHOW;
        } else {
            eventType = com.hyrrapp.modules.automation.enums.EventType.INTERVIEW_CREATED;
        }

        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("interviewId", interview.getId());
        payload.put("applicationId", interview.getApplication() != null ? interview.getApplication().getId() : null);
        payload.put("company", interview.getApplication() != null ? interview.getApplication().getCompanyName() : "Company");
        payload.put("jobTitle", interview.getApplication() != null ? interview.getApplication().getJobTitle() : "Position");
        payload.put("status", newStatus.name());
        payload.put("round", interview.getRound() != null ? interview.getRound().name() : "OTHER");
        payload.put("interviewType", interview.getInterviewType() != null ? interview.getInterviewType().name() : "OTHER");
        payload.put("scheduledAt", interview.getScheduledAt() != null ? interview.getScheduledAt().toString() : null);
        payload.put("durationMinutes", interview.getDurationMinutes());
        payload.put("location", interview.getLocation());
        payload.put("meetingLink", interview.getMeetingLink());
        payload.put("userEmail", user.getEmail());
        payload.put("userName", user.getFirstName() + " " + user.getLastName());

        domainEventPublisher.publish(com.hyrrapp.modules.automation.event.DomainEvent.builder()
                .eventType(eventType)
                .aggregateType("INTERVIEW")
                .aggregateId(interview.getId())
                .userId(user.getId())
                .payload(payload)
                .build());
    }

    private User findUserByEmail(String email) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : "";
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));
    }

    private InterviewResponse responseForActor(Interview interview, User actor) {
        InterviewResponse response = InterviewResponse.fromEntity(interview);
        if (interview.getApplication() != null && interview.getApplication().getUser() != null
                && actor.getId().equals(interview.getApplication().getUser().getId())) {
            response.setNotes(null);
            response.setProviderError(null);
            response.setKeyFocusAreas(null);
            response.setAiMatchScore(null);
            if (response.getCandidate() != null) {
                response.getCandidate().setAiMatchScore(null);
            }
        }
        return response;
    }

    private JobApplication findApplicationForManagement(Long applicationId, User actor) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));
        try {
            applicationRecruiterAuthorization.authorizeApplication(application, actor.getEmail(), "MANAGE_INTERVIEWS");
        } catch (org.springframework.security.access.AccessDeniedException
                 | com.hyrrapp.common.exception.UnauthorizedException denied) {
            throw new ResourceNotFoundException("JobApplication", "id", applicationId);
        }
        return application;
    }

    private Interview findInterviewForManagement(Long interviewId, User actor) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview", "id", interviewId));
        try {
            applicationRecruiterAuthorization.authorizeApplication(
                    interview.getApplication(), actor.getEmail(), "MANAGE_INTERVIEWS");
        } catch (org.springframework.security.access.AccessDeniedException
                 | com.hyrrapp.common.exception.UnauthorizedException denied) {
            throw new ResourceNotFoundException("Interview", "id", interviewId);
        }
        return interview;
    }

    private Interview findInterviewForEvaluation(Long interviewId, User actor) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview", "id", interviewId));
        if (interview.getInterviewer() == null || !actor.getId().equals(interview.getInterviewer().getId())) {
            throw new ResourceNotFoundException("Interview", "id", interviewId);
        }
        Long companyId = applicationRecruiterAuthorization.resolveCompanyId(interview.getApplication());
        companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                .filter(member -> member.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Interview", "id", interviewId));
        return interview;
    }

    private JobApplication findApplicationByIdAndUser(Long applicationId, Long userId) {
        if (userRepository != null) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                // 1. Check if user is the direct applicant
                Optional<JobApplication> directApp = jobApplicationRepository.findByIdAndUserId(applicationId, userId);
                if (directApp.isPresent()) {
                    return directApp.get();
                }

                // 2. Platform Admins have full recruitment access
                if (user.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN || user.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN) {
                    return jobApplicationRepository.findById(applicationId)
                            .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));
                }

                // 3. Organization members are authorized only through persisted tenant ownership.
                JobApplication app = jobApplicationRepository.findById(applicationId)
                        .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));
                try {
                    applicationRecruiterAuthorization.authorizeApplication(app, user.getEmail(), "MANAGE_INTERVIEWS");
                    return app;
                } catch (org.springframework.security.access.AccessDeniedException
                         | com.hyrrapp.common.exception.UnauthorizedException denied) {
                    throw new ResourceNotFoundException("JobApplication", "id", applicationId);
                }
            }
        }

        return jobApplicationRepository.findByIdAndUserId(applicationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));
    }

    private Interview findInterviewByIdAndUser(Long interviewId, Long userId) {
        if (userRepository != null) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                // 1. Direct applicant access
                Optional<Interview> direct = interviewRepository.findByIdAndApplicationUserId(interviewId, userId);
                if (direct.isPresent()) {
                    return direct.get();
                }

                // 2. Check if user is the assigned interviewer or platform admin or company team member
                Optional<Interview> interviewOpt = interviewRepository.findById(interviewId);
                if (interviewOpt.isPresent()) {
                    Interview iv = interviewOpt.get();
                    if (iv.getInterviewer() != null && iv.getInterviewer().getId().equals(userId)) {
                        try {
                            Long companyId = applicationRecruiterAuthorization.resolveCompanyId(iv.getApplication());
                            if (companyMemberRepository.findByCompanyIdAndUserId(companyId, userId)
                                    .filter(member -> member.getStatus() == CompanyMemberStatus.ACTIVE).isPresent()) {
                                return iv;
                            }
                        } catch (org.springframework.security.access.AccessDeniedException denied) {
                            throw new ResourceNotFoundException("Interview", "id", interviewId);
                        }
                        throw new ResourceNotFoundException("Interview", "id", interviewId);
                    }
                    if (user.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN || user.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN) {
                        return iv;
                    }
                    if (iv.getApplication() != null) {
                        try {
                            applicationRecruiterAuthorization.authorizeApplication(
                                    iv.getApplication(), user.getEmail(), "VIEW_INTERVIEWS");
                            return iv;
                        } catch (org.springframework.security.access.AccessDeniedException
                                 | com.hyrrapp.common.exception.UnauthorizedException denied) {
                            throw new ResourceNotFoundException("Interview", "id", interviewId);
                        }
                    }
                }
            }
        }

        return interviewRepository.findByIdAndApplicationUserId(interviewId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview", "id", interviewId));
    }

    private Calendar resolveTargetCalendarForUser(User user, JobApplication application) {
        if (calendarRepository == null) return null;
        // 1. Primary personal calendar
        Optional<Calendar> primary = calendarRepository.findByOwnerUserIdAndIsPrimaryTrue(user.getId());
        if (primary.isPresent()) {
            return primary.get();
        }
        // 2. Any owned calendar
        List<Calendar> userCals = calendarRepository.findByOwnerUserId(user.getId());
        if (userCals != null && !userCals.isEmpty()) {
            return userCals.get(0);
        }
        // 3. Fallback: create personal primary calendar
        Calendar personalCal = Calendar.builder()
                .name(user.getName() != null ? user.getName() + "'s Calendar" : "My Calendar")
                .description("Default personal interview calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(user)
                .timezone("UTC")
                .color("#4F46E5")
                .isPrimary(true)
                .isActive(true)
                .build();
        return calendarRepository.save(personalCal);
    }

    private CalendarEvent syncInterviewToCalendar(Interview interview, User user) {
        if (calendarEventRepository == null || calendarRepository == null) {
            return null;
        }
        try {
            // Check idempotency: avoid duplicate calendar events
            Optional<CalendarEvent> existingOpt = calendarEventRepository.findByInterviewId(interview.getId());
            if (existingOpt.isPresent()) {
                CalendarEvent existing = existingOpt.get();
                existing.setStartTime(interview.getScheduledAt());
                existing.setEndTime(interview.getScheduledAt().plusMinutes(interview.getDurationMinutes()));
                existing.setLocation(interview.getLocation());
                existing.setMeetingLink(interview.getMeetingLink());
                if (interview.getInterviewTitle() != null && !interview.getInterviewTitle().isBlank()) {
                    existing.setTitle(interview.getInterviewTitle());
                }
                return calendarEventRepository.save(existing);
            }

            Calendar calendar = resolveTargetCalendarForUser(user, interview.getApplication());
            if (calendar == null) return null;

            String eventTitle = interview.getInterviewTitle();
            if (eventTitle == null || eventTitle.isBlank()) {
                String candidateName = (interview.getApplication() != null && interview.getApplication().getUser() != null)
                        ? interview.getApplication().getUser().getName()
                        : "Candidate";
                String jobTitle = interview.getApplication() != null ? interview.getApplication().getJobTitle() : "Position";
                eventTitle = "Interview: " + candidateName + " - " + jobTitle + " (" + interview.getRound() + ")";
            }

            CalendarEvent event = CalendarEvent.builder()
                    .calendar(calendar)
                    .title(eventTitle)
                    .description(interview.getDescription() != null ? interview.getDescription() : interview.getNotes())
                    .eventType(CalendarEventType.INTERVIEW)
                    .startTime(interview.getScheduledAt())
                    .endTime(interview.getScheduledAt().plusMinutes(interview.getDurationMinutes()))
                    .isAllDay(false)
                    .timezone(calendar.getTimezone() != null ? calendar.getTimezone() : "UTC")
                    .status(CalendarEventStatus.SCHEDULED)
                    .createdBy(user)
                    .interview(interview)
                    .location(interview.getLocation())
                    .meetingLink(interview.getMeetingLink())
                    .meetingMode(interview.getMeetingMode())
                    .meetingProvider(interview.getMeetingProvider())
                    .meetingStatus(interview.getMeetingStatus())
                    .conferenceId(interview.getConferenceId())
                    .dialInNumber(interview.getDialInNumber())
                    .dialInPin(interview.getDialInPin())
                    .meetingInstructions(interview.getMeetingInstructions())
                    .color("#4F46E5")
                    .build();

            CalendarEvent savedEvent = calendarEventRepository.save(event);

            // Add Candidate Participant
            if (interview.getApplication() != null && interview.getApplication().getUser() != null) {
                User cand = interview.getApplication().getUser();
                CalendarParticipant candParticipant = CalendarParticipant.builder()
                        .event(savedEvent)
                        .user(cand)
                        .email(cand.getEmail())
                        .name(cand.getName() != null ? cand.getName() : cand.getEmail())
                        .role(CalendarParticipantRole.ATTENDEE)
                        .status(CalendarParticipantStatus.NEEDS_ACTION)
                        .invitedAt(LocalDateTime.now())
                        .build();
                savedEvent.getParticipants().add(candParticipant);
            }

            // Add Interviewer Participant
            User interviewerUser = interview.getInterviewer();
            String interviewerEmail = interview.getInterviewerEmail() != null ? interview.getInterviewerEmail() : (interviewerUser != null ? interviewerUser.getEmail() : null);
            String interviewerName = interview.getInterviewerName() != null ? interview.getInterviewerName() : (interviewerUser != null ? interviewerUser.getName() : null);

            if ((interviewerEmail != null || interviewerUser != null) &&
                savedEvent.getParticipants().stream().noneMatch(p -> p.getEmail() != null && p.getEmail().equalsIgnoreCase(interviewerEmail))) {
                CalendarParticipant ivParticipant = CalendarParticipant.builder()
                        .event(savedEvent)
                        .user(interviewerUser)
                        .email(interviewerEmail)
                        .name(interviewerName != null ? interviewerName : interviewerEmail)
                        .role(CalendarParticipantRole.ORGANIZER)
                        .status(CalendarParticipantStatus.ACCEPTED)
                        .invitedAt(LocalDateTime.now())
                        .build();
                savedEvent.getParticipants().add(ivParticipant);
            }

            return calendarEventRepository.save(savedEvent);
        } catch (Exception ex) {
            log.error("Failed to synchronize calendar event for interview ID {}: {}", interview.getId(), ex.getMessage(), ex);
            return null;
        }
    }

    private void syncInterviewUpdatesToCalendar(Interview interview) {
        if (calendarEventRepository == null) return;
        try {
            calendarEventRepository.findByInterviewId(interview.getId()).ifPresent(event -> {
                event.setStartTime(interview.getScheduledAt());
                event.setEndTime(interview.getScheduledAt().plusMinutes(interview.getDurationMinutes()));
                event.setLocation(interview.getLocation());
                event.setMeetingLink(interview.getMeetingLink());
                event.setMeetingMode(interview.getMeetingMode());
                event.setMeetingProvider(interview.getMeetingProvider());
                event.setMeetingStatus(interview.getMeetingStatus());
                event.setConferenceId(interview.getConferenceId());
                event.setDialInNumber(interview.getDialInNumber());
                event.setDialInPin(interview.getDialInPin());
                event.setMeetingInstructions(interview.getMeetingInstructions());
                if (interview.getInterviewTitle() != null && !interview.getInterviewTitle().isBlank()) {
                    event.setTitle(interview.getInterviewTitle());
                }
                calendarEventRepository.save(event);
                log.info("Synchronized updated interview ID {} to calendar event ID {}", interview.getId(), event.getId());
            });
        } catch (Exception ex) {
            log.error("Failed to sync interview update to calendar: {}", ex.getMessage());
        }
    }

    private void syncInterviewRescheduleToCalendar(Interview interview) {
        if (calendarEventRepository == null) return;
        try {
            calendarEventRepository.findByInterviewId(interview.getId()).ifPresent(event -> {
                event.setStartTime(interview.getScheduledAt());
                event.setEndTime(interview.getScheduledAt().plusMinutes(interview.getDurationMinutes()));
                event.setStatus(CalendarEventStatus.SCHEDULED);
                calendarEventRepository.save(event);
                log.info("Synchronized rescheduled interview ID {} to calendar event ID {}", interview.getId(), event.getId());
            });
        } catch (Exception ex) {
            log.error("Failed to sync interview reschedule to calendar: {}", ex.getMessage());
        }
    }

    private void syncInterviewCancellationToCalendar(Interview interview, String reason) {
        if (calendarEventRepository == null) return;
        try {
            calendarEventRepository.findByInterviewId(interview.getId()).ifPresent(event -> {
                event.setStatus(CalendarEventStatus.CANCELLED);
                event.setCancellationReason(reason);
                event.setMeetingStatus(com.hyrrapp.modules.calendar.entity.MeetingStatus.CANCELLED);
                calendarEventRepository.save(event);
                log.info("Synchronized cancelled interview ID {} to calendar event ID {}", interview.getId(), event.getId());
            });
        } catch (Exception ex) {
            log.error("Failed to sync interview cancellation to calendar: {}", ex.getMessage());
        }
    }

    private void syncInterviewCompletionToCalendar(Interview interview) {
        if (calendarEventRepository == null) return;
        try {
            calendarEventRepository.findByInterviewId(interview.getId()).ifPresent(event -> {
                event.setStatus(CalendarEventStatus.COMPLETED);
                calendarEventRepository.save(event);
                log.info("Synchronized completed interview ID {} to calendar event ID {}", interview.getId(), event.getId());
            });
        } catch (Exception ex) {
            log.error("Failed to sync interview completion to calendar: {}", ex.getMessage());
        }
    }

    private String getInitials(String name) {
        if (name == null || name.isBlank()) return "NA";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }
}
