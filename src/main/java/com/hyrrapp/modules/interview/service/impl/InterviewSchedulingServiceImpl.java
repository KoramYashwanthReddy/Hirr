package com.hyrrapp.modules.interview.service.impl;

import com.hyrrapp.common.exception.ApplicationNotInInterviewStageException;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.InvalidInterviewStatusTransitionException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.CreateAvailabilityExceptionRequest;
import com.hyrrapp.modules.calendar.dto.UpdateWorkingHoursRequest;
import com.hyrrapp.modules.calendar.dto.UserAvailabilityExceptionDto;
import com.hyrrapp.modules.calendar.dto.WorkingHoursDto;
import com.hyrrapp.modules.calendar.entity.UserAvailabilityException;
import com.hyrrapp.modules.calendar.repository.UserAvailabilityExceptionRepository;
import com.hyrrapp.modules.calendar.service.CalendarAvailabilityService;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.dto.*;
import com.hyrrapp.modules.interview.enums.AssignmentStatus;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewAssignment;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import com.hyrrapp.modules.interview.mapper.InterviewMapper;
import com.hyrrapp.modules.interview.event.InterviewCancelledEvent;
import com.hyrrapp.modules.interview.event.InterviewRescheduledEvent;
import com.hyrrapp.modules.interview.event.InterviewScheduledEvent;
import com.hyrrapp.modules.interview.repository.InterviewAssignmentRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import com.hyrrapp.modules.interview.service.InterviewConflictDetectionService;
import com.hyrrapp.modules.interview.service.InterviewSchedulingService;
import com.hyrrapp.modules.interview.service.InterviewTimezoneService;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.metering.dto.RecordUsageRequest;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.quota.QuotaExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class InterviewSchedulingServiceImpl implements InterviewSchedulingService {

    private static final Set<InterviewStatus> RESCHEDULABLE_STATUSES = Set.of(
            InterviewStatus.SCHEDULED,
            InterviewStatus.RESCHEDULED
    );

    private static final String FEATURE_CONFLICT_DETECTION = "interview.scheduling.conflict_detection";
    private static final String FEATURE_CUSTOM_TIMEZONES = "interview.scheduling.custom_timezones";
    private static final String FEATURE_MULTI_INTERVIEWER = "interview.scheduling.multi_interviewer";
    private static final String FEATURE_SCHEDULED_LIMIT = "interview.scheduling.monthly_scheduled_limit";
    private static final String METRIC_INTERVIEWS_SCHEDULED = "company.interviews.scheduled";

    private final InterviewRepository interviewRepository;
    private final InterviewAssignmentRepository interviewAssignmentRepository;
    private final InterviewStatusHistoryRepository interviewStatusHistoryRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final InterviewTimezoneService timezoneService;
    private final InterviewConflictDetectionService conflictDetectionService;
    private final CalendarAvailabilityService calendarAvailabilityService;
    private final UserAvailabilityExceptionRepository userAvailabilityExceptionRepository;

    private final ObjectProvider<BillingAccountRepository> billingAccountRepositoryProvider;
    private final ObjectProvider<EntitlementEvaluationService> entitlementEvaluationServiceProvider;
    private final ObjectProvider<UsageMeteringService> usageMeteringServiceProvider;

    @Autowired(required = false)
    private org.springframework.context.ApplicationEventPublisher applicationEventPublisher;

    @Autowired
    public InterviewSchedulingServiceImpl(
            InterviewRepository interviewRepository,
            InterviewAssignmentRepository interviewAssignmentRepository,
            InterviewStatusHistoryRepository interviewStatusHistoryRepository,
            JobApplicationRepository jobApplicationRepository,
            UserRepository userRepository,
            CompanyMemberRepository companyMemberRepository,
            InterviewTimezoneService timezoneService,
            InterviewConflictDetectionService conflictDetectionService,
            CalendarAvailabilityService calendarAvailabilityService,
            UserAvailabilityExceptionRepository userAvailabilityExceptionRepository,
            ObjectProvider<BillingAccountRepository> billingAccountRepositoryProvider,
            ObjectProvider<EntitlementEvaluationService> entitlementEvaluationServiceProvider,
            ObjectProvider<UsageMeteringService> usageMeteringServiceProvider
    ) {
        this.interviewRepository = interviewRepository;
        this.interviewAssignmentRepository = interviewAssignmentRepository;
        this.interviewStatusHistoryRepository = interviewStatusHistoryRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.userRepository = userRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.timezoneService = timezoneService;
        this.conflictDetectionService = conflictDetectionService;
        this.calendarAvailabilityService = calendarAvailabilityService;
        this.userAvailabilityExceptionRepository = userAvailabilityExceptionRepository;
        this.billingAccountRepositoryProvider = billingAccountRepositoryProvider;
        this.entitlementEvaluationServiceProvider = entitlementEvaluationServiceProvider;
        this.usageMeteringServiceProvider = usageMeteringServiceProvider;
    }

    public InterviewSchedulingServiceImpl(
            InterviewRepository interviewRepository,
            InterviewAssignmentRepository interviewAssignmentRepository,
            InterviewStatusHistoryRepository interviewStatusHistoryRepository,
            JobApplicationRepository jobApplicationRepository,
            UserRepository userRepository,
            CompanyMemberRepository companyMemberRepository,
            InterviewTimezoneService timezoneService,
            InterviewConflictDetectionService conflictDetectionService,
            CalendarAvailabilityService calendarAvailabilityService,
            UserAvailabilityExceptionRepository userAvailabilityExceptionRepository
    ) {
        this(
                interviewRepository,
                interviewAssignmentRepository,
                interviewStatusHistoryRepository,
                jobApplicationRepository,
                userRepository,
                companyMemberRepository,
                timezoneService,
                conflictDetectionService,
                calendarAvailabilityService,
                userAvailabilityExceptionRepository,
                null,
                null,
                null
        );
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewConflictCheckResponse checkConflicts(Long companyId, InterviewScheduleConflictCheckRequest request, String actorEmail) {
        if (request.getScheduledAt() == null) {
            throw new BadRequestException("Proposed start time is required");
        }
        int duration = request.getDurationMinutes() != null ? request.getDurationMinutes() : 60;
        String tz = request.getTimezone() != null && !request.getTimezone().isBlank() ? request.getTimezone().trim() : "UTC";

        enforceFeatureAccess(companyId, FEATURE_CONFLICT_DETECTION, "Conflict Detection & Availability Matrix");
        if (!isUtcTimezone(tz)) {
            enforceFeatureAccess(companyId, FEATURE_CUSTOM_TIMEZONES, "Custom Timezone Coordination");
        }
        if (request.getInterviewerIds() != null && request.getInterviewerIds().size() > 1) {
            enforceFeatureAccess(companyId, FEATURE_MULTI_INTERVIEWER, "Multi-Interviewer Panel Coordination");
        }

        LocalDateTime utcProposedStart = timezoneService.toUtcInstant(request.getScheduledAt(), tz);

        return conflictDetectionService.detectConflicts(
                companyId,
                request.getInterviewId(),
                request.getApplicationId(),
                request.getInterviewerIds(),
                utcProposedStart,
                duration,
                request.getInterviewId()
        );
    }

    @Override
    @Transactional
    public InterviewResponse scheduleInterview(Long companyId, Long interviewId, ScheduleInterviewRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        Interview interview = interviewRepository.findByIdAndCompanyId(interviewId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found for id: " + interviewId));

        JobApplication application = interview.getApplication();
        if (application != null) {
            ApplicationStatus appStatus = application.getStatus();
            if (appStatus == ApplicationStatus.HIRED || appStatus == ApplicationStatus.REJECTED || appStatus == ApplicationStatus.WITHDRAWN) {
                throw new ApplicationNotInInterviewStageException("Cannot schedule interview: application is in terminal state " + appStatus);
            }
        }

        enforceSchedulingQuota(companyId);

        int duration = request.getDurationMinutes() != null && request.getDurationMinutes() > 0
                ? request.getDurationMinutes()
                : (interview.getDurationMinutes() != null ? interview.getDurationMinutes() : 60);

        String tz = request.getTimezone() != null && !request.getTimezone().isBlank() ? request.getTimezone().trim() : "UTC";
        if (!isUtcTimezone(tz)) {
            enforceFeatureAccess(companyId, FEATURE_CUSTOM_TIMEZONES, "Custom Timezone Coordination");
        }

        List<Long> interviewerIds = request.getInterviewerIds() != null ? new ArrayList<>(request.getInterviewerIds()) : new ArrayList<>();
        if (interview.getInterviewer() != null && interview.getInterviewer().getId() != null && !interviewerIds.contains(interview.getInterviewer().getId())) {
            interviewerIds.add(interview.getInterviewer().getId());
        }

        if (interviewerIds.size() > 1) {
            enforceFeatureAccess(companyId, FEATURE_MULTI_INTERVIEWER, "Multi-Interviewer Panel Coordination");
        }

        enforceFeatureAccess(companyId, FEATURE_CONFLICT_DETECTION, "Conflict Detection & Availability Matrix");

        LocalDateTime utcStart = timezoneService.toUtcInstant(request.getScheduledAt(), tz);

        // Atomic revalidation at persistence point inside database transaction
        conflictDetectionService.validateNoConflict(
                companyId,
                interviewId,
                interview.getApplicationId(),
                interviewerIds.isEmpty() ? null : interviewerIds,
                utcStart,
                duration,
                null
        );

        InterviewStatus previousStatus = interview.getStatus();
        interview.setScheduledAt(utcStart);
        interview.setTimezone(tz);
        interview.setDurationMinutes(duration);
        interview.setStatus(InterviewStatus.SCHEDULED);
        if (request.getInterviewType() != null) interview.setInterviewType(request.getInterviewType());
        if (request.getLocation() != null) interview.setLocation(request.getLocation());
        if (request.getMeetingLink() != null) interview.setMeetingLink(request.getMeetingLink());
        if (request.getMeetingPlatform() != null) interview.setMeetingPlatform(request.getMeetingPlatform());
        if (request.getNotes() != null) interview.setNotes(request.getNotes());

        Interview saved = interviewRepository.save(interview);
        recordStatusHistory(saved, previousStatus, InterviewStatus.SCHEDULED, "Scheduled via Interview Scheduling Engine", actor);

        recordSchedulingUsage(companyId, actor != null ? actor.getId() : null, saved.getId());

        log.info("Scheduled interview id={} at UTC {} (client tz: {})", saved.getId(), saved.getScheduledAt(), tz);
        if (applicationEventPublisher != null) {
            applicationEventPublisher.publishEvent(new InterviewScheduledEvent(saved.getId(), actorEmail));
        }
        return InterviewMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public InterviewResponse rescheduleInterview(Long companyId, Long interviewId, InterviewRescheduleRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        Interview interview = interviewRepository.findByIdAndCompanyId(interviewId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found for id: " + interviewId));

        InterviewStatus currentStatus = interview.getStatus();
        if (!RESCHEDULABLE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot reschedule interview in status " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be rescheduled."
            );
        }

        int duration = request.getDurationMinutes() != null && request.getDurationMinutes() > 0
                ? request.getDurationMinutes()
                : interview.getDurationMinutes();

        String tz = request.getTimezone() != null && !request.getTimezone().isBlank() ? request.getTimezone().trim() : "UTC";
        if (!isUtcTimezone(tz)) {
            enforceFeatureAccess(companyId, FEATURE_CUSTOM_TIMEZONES, "Custom Timezone Coordination");
        }
        enforceFeatureAccess(companyId, FEATURE_CONFLICT_DETECTION, "Conflict Detection & Availability Matrix");

        LocalDateTime utcNewStart = timezoneService.toUtcInstant(request.getScheduledAt(), tz);

        List<Long> interviewerIds = new ArrayList<>();
        if (interview.getInterviewer() != null && interview.getInterviewer().getId() != null) {
            interviewerIds.add(interview.getInterviewer().getId());
        }

        // Exclude the current interview itself from conflict check; if validation fails, original booking stays preserved!
        conflictDetectionService.validateNoConflict(
                companyId,
                interviewId,
                interview.getApplicationId(),
                interviewerIds,
                utcNewStart,
                duration,
                interview.getId()
        );

        interview.setScheduledAt(utcNewStart);
        interview.setTimezone(tz);
        interview.setDurationMinutes(duration);
        interview.setStatus(InterviewStatus.RESCHEDULED);
        interview.setRescheduleCount((interview.getRescheduleCount() != null ? interview.getRescheduleCount() : 0) + 1);
        interview.setLastRescheduledAt(LocalDateTime.now());

        Interview saved = interviewRepository.save(interview);
        String reason = request.getReason() != null ? request.getReason().trim() : "Rescheduled via Interview Scheduling Engine";
        recordStatusHistory(saved, currentStatus, InterviewStatus.RESCHEDULED, reason, actor);

        log.info("Rescheduled interview id={} to UTC {} (client tz: {}), reason='{}'", saved.getId(), utcNewStart, tz, reason);
        if (applicationEventPublisher != null) {
            applicationEventPublisher.publishEvent(new InterviewRescheduledEvent(saved.getId(), actorEmail));
        }
        return InterviewMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public InterviewResponse cancelInterview(Long companyId, Long interviewId, CancelInterviewRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        Interview interview = interviewRepository.findByIdAndCompanyId(interviewId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found for id: " + interviewId));

        InterviewStatus currentStatus = interview.getStatus();
        if (currentStatus == InterviewStatus.CANCELLED || currentStatus == InterviewStatus.COMPLETED) {
            throw new InvalidInterviewStatusTransitionException("Cannot cancel an interview that is already " + currentStatus);
        }

        String reason = request.getReason() != null ? request.getReason().trim() : "Cancelled by recruiter";
        interview.setStatus(InterviewStatus.CANCELLED);
        interview.setCancellationReason(reason);

        Interview saved = interviewRepository.save(interview);
        recordStatusHistory(saved, currentStatus, InterviewStatus.CANCELLED, reason, actor);

        log.info("Cancelled interview id={} by user={}, reason='{}'", saved.getId(), actor.getEmail(), reason);
        if (applicationEventPublisher != null) {
            applicationEventPublisher.publishEvent(new InterviewCancelledEvent(saved.getId(), actor.getEmail()));
        }
        return InterviewMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewScheduleDetailDto getInterviewSchedule(Long companyId, Long interviewId, String actorEmail, String targetTimezone) {
        Interview interview = interviewRepository.findByIdAndCompanyId(interviewId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found for id: " + interviewId));

        return buildScheduleDetail(interview, targetTimezone);
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewScheduleDetailDto getCandidateSchedule(Long candidateUserId, Long interviewId, String targetTimezone) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found for id: " + interviewId));

        if (interview.getApplication() == null || interview.getApplication().getUser() == null
                || !Objects.equals(interview.getApplication().getUser().getId(), candidateUserId)) {
            throw new UnauthorizedException("Access denied: candidate does not own this interview schedule");
        }

        // Return privacy-safe schedule view without internal recruiter notes
        InterviewScheduleDetailDto detail = buildScheduleDetail(interview, targetTimezone);
        detail.setNotes(null); // Private recruiter notes withheld
        return detail;
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewScheduleDetailDto> listCandidateInterviews(Long candidateUserId, Long applicationId) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found for id: " + applicationId));

        if (application.getUser() == null || !Objects.equals(application.getUser().getId(), candidateUserId)) {
            throw new UnauthorizedException("Access denied: candidate does not own this application");
        }

        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(applicationId);
        return interviews.stream()
                .map(iv -> {
                    InterviewScheduleDetailDto d = buildScheduleDetail(iv, "UTC");
                    d.setNotes(null);
                    return d;
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewerAvailabilityDto getInterviewerAvailability(Long companyId, Long interviewerId, LocalDate fromDate, LocalDate toDate, String actorEmail) {
        verifyCompanyMember(interviewerId, companyId);
        User interviewer = userRepository.findById(interviewerId)
                .orElseThrow(() -> new ResourceNotFoundException("Interviewer user not found for id: " + interviewerId));

        WorkingHoursDto wh = calendarAvailabilityService.getWorkingHours(interviewerId, actorEmail);
        LocalDate start = fromDate != null ? fromDate : LocalDate.now();
        LocalDate end = toDate != null ? toDate : start.plusDays(14);
        List<UserAvailabilityExceptionDto> exceptions = calendarAvailabilityService.getExceptions(interviewerId, start, end, actorEmail);

        return InterviewerAvailabilityDto.builder()
                .interviewerId(interviewer.getId())
                .name(interviewer.getName())
                .email(interviewer.getEmail())
                .timezone(interviewer.getTimezone() != null ? interviewer.getTimezone() : "UTC")
                .workingHours(wh)
                .exceptions(exceptions)
                .build();
    }

    @Override
    @Transactional
    public WorkingHoursDto updateInterviewerWorkingHours(Long companyId, Long interviewerId, UpdateWorkingHoursRequest request, String actorEmail) {
        verifyCompanyMember(interviewerId, companyId);
        return calendarAvailabilityService.updateWorkingHours(interviewerId, request, actorEmail);
    }

    @Override
    @Transactional
    public UserAvailabilityExceptionDto createInterviewerException(Long companyId, Long interviewerId, CreateAvailabilityExceptionRequest request, String actorEmail) {
        verifyCompanyMember(interviewerId, companyId);
        return calendarAvailabilityService.createException(interviewerId, request, actorEmail);
    }

    @Override
    @Transactional
    public void deleteInterviewerException(Long companyId, Long interviewerId, Long exceptionId, String actorEmail) {
        verifyCompanyMember(interviewerId, companyId);
        UserAvailabilityException ex = userAvailabilityExceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Availability exception not found for id: " + exceptionId));
        if (!Objects.equals(ex.getUser().getId(), interviewerId)) {
            throw new BadRequestException("Exception does not belong to specified interviewer");
        }
        calendarAvailabilityService.deleteException(exceptionId, actorEmail);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findAvailableSlots(Long companyId, Long interviewId, FindAvailableSlotsRequest request, String actorEmail) {
        Interview interview = interviewRepository.findByIdAndCompanyId(interviewId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found for id: " + interviewId));

        enforceFeatureAccess(companyId, FEATURE_CONFLICT_DETECTION, "Conflict Detection & Availability Matrix");

        LocalDate start = request.getFromDate() != null ? request.getFromDate() : LocalDate.now().plusDays(1);
        LocalDate end = request.getToDate() != null ? request.getToDate() : start.plusDays(7);
        int dur = request.getDurationMinutes() != null ? request.getDurationMinutes() : 60;
        String tz = request.getTimezone() != null ? request.getTimezone() : "UTC";

        if (!isUtcTimezone(tz)) {
            enforceFeatureAccess(companyId, FEATURE_CUSTOM_TIMEZONES, "Custom Timezone Coordination");
        }
        if (request.getInterviewerIds() != null && request.getInterviewerIds().size() > 1) {
            enforceFeatureAccess(companyId, FEATURE_MULTI_INTERVIEWER, "Multi-Interviewer Panel Coordination");
        }

        List<String> suggestedSlots = new ArrayList<>();
        // Scan standard daytime slots (9:00, 11:00, 14:00, 16:00) across dates
        LocalDate current = start;
        while (!current.isAfter(end) && suggestedSlots.size() < 10) {
            int[] hours = {9, 11, 14, 16};
            for (int h : hours) {
                LocalDateTime candidateStart = current.atTime(h, 0);
                LocalDateTime candidateUtc = timezoneService.toUtcInstant(candidateStart, tz);

                InterviewConflictCheckResponse check = conflictDetectionService.detectConflicts(
                        companyId, interviewId, interview.getApplicationId(), request.getInterviewerIds(), candidateUtc, dur, interviewId
                );
                if (!check.isHasConflict()) {
                    suggestedSlots.add(candidateStart + " [" + tz + "]");
                }
            }
            current = current.plusDays(1);
        }

        return suggestedSlots;
    }

    private void enforceFeatureAccess(Long companyId, String featureCode, String featureName) {
        if (companyId == null || entitlementEvaluationServiceProvider == null || billingAccountRepositoryProvider == null) {
            return;
        }
        BillingAccountRepository billingRepo = billingAccountRepositoryProvider.getIfAvailable();
        EntitlementEvaluationService entitlementService = entitlementEvaluationServiceProvider.getIfAvailable();
        if (billingRepo == null || entitlementService == null) {
            return;
        }
        Optional<BillingAccountEntity> accountOpt = billingRepo.findByCompanyId(companyId);
        if (accountOpt.isPresent()) {
            Long billingAccountId = accountOpt.get().getId();
            if (!entitlementService.hasCapability(billingAccountId, featureCode)) {
                throw new FeatureNotEntitledException(featureCode, billingAccountId,
                        "Company subscription is not entitled to " + featureName + " [" + featureCode + "]");
            }
        }
    }

    private void enforceSchedulingQuota(Long companyId) {
        if (companyId == null || entitlementEvaluationServiceProvider == null || billingAccountRepositoryProvider == null) {
            return;
        }
        BillingAccountRepository billingRepo = billingAccountRepositoryProvider.getIfAvailable();
        EntitlementEvaluationService entitlementService = entitlementEvaluationServiceProvider.getIfAvailable();
        if (billingRepo == null || entitlementService == null) {
            return;
        }
        Optional<BillingAccountEntity> accountOpt = billingRepo.findByCompanyId(companyId);
        if (accountOpt.isPresent()) {
            Long billingAccountId = accountOpt.get().getId();
            long limit = entitlementService.getNumericLimit(billingAccountId, FEATURE_SCHEDULED_LIMIT);
            if (limit > 0) {
                long currentCount = interviewRepository.countByCompanyId(companyId);
                if (currentCount >= limit) {
                    throw new QuotaExceededException(METRIC_INTERVIEWS_SCHEDULED,
                            BigDecimal.valueOf(currentCount),
                            BigDecimal.valueOf(limit),
                            BigDecimal.ONE);
                }
            }
        }
    }

    private void recordSchedulingUsage(Long companyId, Long userId, Long interviewId) {
        if (companyId == null || usageMeteringServiceProvider == null || billingAccountRepositoryProvider == null) {
            return;
        }
        BillingAccountRepository billingRepo = billingAccountRepositoryProvider.getIfAvailable();
        UsageMeteringService meteringService = usageMeteringServiceProvider.getIfAvailable();
        if (billingRepo == null || meteringService == null) {
            return;
        }
        try {
            Optional<BillingAccountEntity> accountOpt = billingRepo.findByCompanyId(companyId);
            if (accountOpt.isPresent()) {
                RecordUsageRequest usageReq = RecordUsageRequest.builder()
                        .billingAccountId(accountOpt.get().getId())
                        .companyId(companyId)
                        .userId(userId)
                        .metricKey(METRIC_INTERVIEWS_SCHEDULED)
                        .quantity(BigDecimal.ONE)
                        .measurementUnit("interviews")
                        .sourceType("API")
                        .idempotencyKey("sched-" + interviewId + "-" + UUID.randomUUID())
                        .resourceId(String.valueOf(interviewId))
                        .build();
                meteringService.recordUsage(usageReq);
            }
        } catch (Exception ex) {
            log.warn("Failed to record interview scheduling usage metric: {}", ex.getMessage());
        }
    }

    private boolean isUtcTimezone(String tz) {
        if (tz == null || tz.isBlank()) {
            return true;
        }
        String trimmed = tz.trim();
        return "UTC".equalsIgnoreCase(trimmed) || "Etc/UTC".equalsIgnoreCase(trimmed)
                || "Z".equalsIgnoreCase(trimmed) || "GMT".equalsIgnoreCase(trimmed);
    }

    private InterviewScheduleDetailDto buildScheduleDetail(Interview interview, String targetTimezone) {
        String tz = targetTimezone != null && !targetTimezone.isBlank() ? targetTimezone : (interview.getTimezone() != null ? interview.getTimezone() : "UTC");
        String candTz = (interview.getApplication() != null && interview.getApplication().getUser() != null && interview.getApplication().getUser().getTimezone() != null)
                ? interview.getApplication().getUser().getTimezone() : "UTC";
        String ivTz = (interview.getInterviewer() != null && interview.getInterviewer().getTimezone() != null)
                ? interview.getInterviewer().getTimezone() : tz;

        LocalDateTime utcScheduled = interview.getScheduledAt();
        String candidateTime = timezoneService.formatLocalDisplay(utcScheduled, candTz);
        String interviewerTime = timezoneService.formatLocalDisplay(utcScheduled, ivTz);
        String recruiterTime = timezoneService.formatLocalDisplay(utcScheduled, tz);

        List<InterviewAssignmentDto> assignmentDtos = interviewAssignmentRepository.findByInterviewId(interview.getId()).stream()
                .map(a -> {
                    User u = a.getInterviewer();
                    return InterviewAssignmentDto.builder()
                            .id(a.getId())
                            .interviewId(a.getInterviewId())
                            .companyId(a.getCompanyId())
                            .interviewerId(a.getInterviewerId())
                            .interviewerName(u != null ? u.getName() : null)
                            .interviewerEmail(u != null ? u.getEmail() : null)
                            .role(a.getRole())
                            .status(a.getStatus())
                            .assignedByUserId(a.getAssignedByUserId())
                            .notes(a.getNotes())
                            .reassignmentReason(a.getReassignmentReason())
                            .createdAt(a.getCreatedAt())
                            .updatedAt(a.getUpdatedAt())
                            .build();
                })
                .collect(Collectors.toList());

        String candName = (interview.getApplication() != null && interview.getApplication().getUser() != null)
                ? interview.getApplication().getUser().getName() : null;
        String candEmail = (interview.getApplication() != null && interview.getApplication().getUser() != null)
                ? interview.getApplication().getUser().getEmail() : null;
        String jobTitle = interview.getApplication() != null ? interview.getApplication().getJobTitle() : null;

        return InterviewScheduleDetailDto.builder()
                .interviewId(interview.getId())
                .applicationId(interview.getApplicationId())
                .companyId(interview.getCompanyId())
                .candidateName(candName)
                .candidateEmail(candEmail)
                .jobTitle(jobTitle)
                .roundName(interview.getStage() != null ? interview.getStage() : (interview.getRound() != null ? interview.getRound().name() : null))
                .round(interview.getRound())
                .interviewType(interview.getInterviewType())
                .status(interview.getStatus())
                .scheduledAt(interview.getScheduledAt())
                .durationMinutes(interview.getDurationMinutes())
                .timezone(interview.getTimezone())
                .localTimeCandidate(candidateTime)
                .localTimeInterviewer(interviewerTime)
                .localTimeRecruiter(recruiterTime)
                .location(interview.getLocation())
                .meetingLink(interview.getMeetingLink())
                .meetingPlatform(interview.getMeetingPlatform())
                .cancellationReason(interview.getCancellationReason())
                .notes(interview.getNotes())
                .assignedInterviewers(assignmentDtos)
                .build();
    }

    private void recordStatusHistory(Interview interview, InterviewStatus prevStatus, InterviewStatus newStatus, String reason, User actor) {
        InterviewStatusHistory history = InterviewStatusHistory.builder()
                .interview(interview)
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .changedAt(LocalDateTime.now())
                .reason(reason)
                .changedBy(actor)
                .build();
        interviewStatusHistoryRepository.save(history);
    }

    private void verifyCompanyMember(Long userId, Long companyId) {
        boolean isMember = companyMemberRepository.findByUserIdAndCompanyId(userId, companyId)
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();
        if (!isMember) {
            throw new BadRequestException("Interviewer user ID " + userId + " is not an active member of company " + companyId);
        }
    }

    private User findUserByEmail(String email) {
        if (email == null) return null;
        return userRepository.findByEmail(email).orElse(null);
    }
}
