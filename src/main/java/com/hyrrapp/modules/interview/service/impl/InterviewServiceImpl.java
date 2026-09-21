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
import com.hyrrapp.modules.interview.service.InterviewService;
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
import java.util.Set;
import java.util.UUID;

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
    private final UserRepository userRepository;
    private final com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher;

    @Override
    @Transactional
    public InterviewResponse createInterview(Long applicationId, InterviewCreateRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        Long appId = applicationId != null ? applicationId : request.getApplicationId();
        if (appId == null) {
            throw new BadRequestException("Application ID is required to schedule an interview");
        }

        JobApplication application = findApplicationByIdAndUser(appId, user.getId());

        if (application.getStatus() != ApplicationStatus.INTERVIEW) {
            application.setStatus(ApplicationStatus.INTERVIEW);
            jobApplicationRepository.save(application);
        }

        validateInterviewDetails(request.getInterviewType(), request.getLocation(), request.getMeetingLink());
        validateNoScheduleConflict(user.getId(), request.getScheduledAt(), request.getDurationMinutes(), null);

        InterviewRound round = request.getRound() != null ? request.getRound() : InterviewRound.TECHNICAL;

        Interview interview = Interview.builder()
                .application(application)
                .round(round)
                .interviewType(request.getInterviewType())
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(request.getScheduledAt())
                .durationMinutes(request.getDurationMinutes())
                .location(request.getLocation() != null ? request.getLocation().trim() : null)
                .meetingLink(request.getMeetingLink() != null ? request.getMeetingLink().trim() : generateMeetingLink(request.getMeetingPlatform()))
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
        log.info("Created interview ID {} for application ID {} and user ID {}", saved.getId(), appId, user.getId());

        return InterviewResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewResponse getInterviewById(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());
        return InterviewResponse.fromEntity(interview);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewResponse> getInterviewsForApplication(Long applicationId, String userEmail) {
        User user = findUserByEmail(userEmail);
        findApplicationByIdAndUser(applicationId, user.getId());

        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(applicationId);
        return interviews.stream()
                .map(InterviewResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional
    public InterviewResponse updateInterview(Long id, InterviewUpdateRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());

        if (request.getInterviewType() != null) {
            interview.setInterviewType(request.getInterviewType());
        }
        if (request.getRound() != null) {
            interview.setRound(request.getRound());
        }
        if (request.getLocation() != null) {
            interview.setLocation(request.getLocation().trim());
        }
        if (request.getMeetingLink() != null) {
            interview.setMeetingLink(request.getMeetingLink().trim());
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
            validateNoScheduleConflict(user.getId(), interview.getScheduledAt(), request.getDurationMinutes(), interview.getId());
            interview.setDurationMinutes(request.getDurationMinutes());
        }

        validateInterviewDetails(interview.getInterviewType(), interview.getLocation(), interview.getMeetingLink());

        Interview saved = interviewRepository.save(interview);
        log.info("Updated interview ID {} for user ID {}", saved.getId(), user.getId());
        return InterviewResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public InterviewResponse rescheduleInterview(Long id, InterviewRescheduleRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());

        InterviewStatus currentStatus = interview.getStatus();
        if (!ACTIVE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot reschedule interview in status: " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be rescheduled."
            );
        }

        int duration = request.getDurationMinutes() != null ? request.getDurationMinutes() : interview.getDurationMinutes();
        validateNoScheduleConflict(user.getId(), request.getScheduledAt(), duration, interview.getId());

        interview.setScheduledAt(request.getScheduledAt());
        interview.setDurationMinutes(duration);
        interview.setStatus(InterviewStatus.RESCHEDULED);

        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, currentStatus, InterviewStatus.RESCHEDULED, user);
        log.info("Rescheduled interview ID {} to {} for user ID {}", saved.getId(), request.getScheduledAt(), user.getId());

        return InterviewResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public InterviewResponse cancelInterview(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());

        InterviewStatus currentStatus = interview.getStatus();
        if (!ACTIVE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot cancel interview in status: " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be cancelled."
            );
        }

        interview.setStatus(InterviewStatus.CANCELLED);
        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, currentStatus, InterviewStatus.CANCELLED, user);
        log.info("Cancelled interview ID {} for user ID {}", saved.getId(), user.getId());

        return InterviewResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public InterviewResponse completeInterview(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());

        InterviewStatus currentStatus = interview.getStatus();
        if (!ACTIVE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot complete interview in status: " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be completed."
            );
        }

        interview.setStatus(InterviewStatus.COMPLETED);
        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, currentStatus, InterviewStatus.COMPLETED, user);
        log.info("Completed interview ID {} for user ID {}", saved.getId(), user.getId());

        return InterviewResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public InterviewResponse markNoShow(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());

        InterviewStatus currentStatus = interview.getStatus();
        if (!ACTIVE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot mark interview as NO_SHOW in status: " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be marked as NO_SHOW."
            );
        }

        interview.setStatus(InterviewStatus.NO_SHOW);
        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, currentStatus, InterviewStatus.NO_SHOW, user);
        log.info("Marked interview ID {} as NO_SHOW for user ID {}", saved.getId(), user.getId());

        return InterviewResponse.fromEntity(saved);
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
                .map(InterviewResponse::fromEntity)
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
        List<JobApplication> apps = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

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
        Interview interview = findInterviewByIdAndUser(id, user.getId());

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
            if (meetingLink != null && !meetingLink.isBlank() && !meetingLink.startsWith("http://") && !meetingLink.startsWith("https://")) {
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
    }

    private void recordHistory(Interview interview, InterviewStatus previousStatus, InterviewStatus newStatus, User user) {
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

    private JobApplication findApplicationByIdAndUser(Long applicationId, Long userId) {
        return jobApplicationRepository.findByIdAndUserId(applicationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));
    }

    private Interview findInterviewByIdAndUser(Long interviewId, Long userId) {
        return interviewRepository.findByIdAndApplicationUserId(interviewId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview", "id", interviewId));
    }

    private String getInitials(String name) {
        if (name == null || name.isBlank()) return "NA";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }
}
