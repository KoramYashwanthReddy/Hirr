package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.service.JobSearchService;
import com.hyrrapp.modules.user.dto.JobAlertDto;
import com.hyrrapp.modules.user.dto.JobAlertEvaluationResultDto;
import com.hyrrapp.modules.user.entity.JobAlert;
import com.hyrrapp.modules.user.entity.JobAlertDelivery;
import com.hyrrapp.modules.user.repository.JobAlertDeliveryRepository;
import com.hyrrapp.modules.user.repository.JobAlertRepository;
import com.hyrrapp.modules.user.service.JobAlertService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobAlertServiceImpl implements JobAlertService {

    private final JobAlertRepository jobAlertRepository;
    private final JobAlertDeliveryRepository jobAlertDeliveryRepository;
    private final UserRepository userRepository;
    private final JobSearchService jobSearchService;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public List<JobAlertDto> getUserAlerts(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }

        List<JobAlert> alerts = jobAlertRepository.findByUserIdOrderByCreatedAtDesc(userId);

        // Seed default alerts on first access if none exist
        if (alerts.isEmpty()) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                JobAlert a1 = JobAlert.builder().user(user).title("Junior Java Developer").location("Bengaluru, Karnataka, India").frequency("daily").notificationType("email_and_notification").status("ACTIVE").build();
                JobAlert a2 = JobAlert.builder().user(user).title("Backend Engineer").location("Remote").frequency("daily").notificationType("email_and_notification").status("ACTIVE").build();
                JobAlert a3 = JobAlert.builder().user(user).title("Frontend Developer").location("Hyderabad, Telangana, India").frequency("daily").notificationType("email_and_notification").status("ACTIVE").build();

                alerts = jobAlertRepository.saveAll(List.of(a1, a2, a3));
            }
        }

        return alerts.stream().map(this::toDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public JobAlertDto getAlertById(Long userId, Long alertId) {
        JobAlert alert = getOwnedAlert(userId, alertId);
        return toDto(alert);
    }

    @Override
    @Transactional
    public JobAlertDto createAlert(Long userId, JobAlertDto request) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }
        if (request == null || request.getTitle() == null || request.getTitle().trim().isEmpty()) {
            throw new BadRequestException("Alert title is required");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        String freq = request.getFrequency() != null ? request.getFrequency().trim().toLowerCase() : "daily";
        if (!List.of("immediate", "daily", "weekly").contains(freq)) {
            freq = "daily";
        }

        String notifType = request.getNotificationType() != null ? request.getNotificationType().trim() : "email_and_notification";

        JobAlert alert = JobAlert.builder()
                .user(user)
                .title(request.getTitle().trim())
                .location(request.getLocation() != null ? request.getLocation().trim() : null)
                .query(request.getQuery() != null ? request.getQuery().trim() : request.getTitle().trim())
                .department(request.getDepartment() != null ? request.getDepartment().trim() : null)
                .workplace(request.getWorkplace() != null ? request.getWorkplace().trim() : null)
                .employmentType(request.getEmploymentType() != null ? request.getEmploymentType().trim() : null)
                .experienceLevel(request.getExperienceLevel() != null ? request.getExperienceLevel().trim() : null)
                .salaryMin(request.getSalaryMin())
                .salaryMax(request.getSalaryMax())
                .currency(request.getCurrency() != null ? request.getCurrency().trim() : "INR")
                .skills(request.getSkills() != null ? request.getSkills().trim() : null)
                .frequency(freq)
                .notificationType(notifType)
                .status("ACTIVE")
                .build();

        JobAlert saved = jobAlertRepository.save(alert);
        log.info("User {} created job alert '{}' (ID: {})", userId, saved.getTitle(), saved.getId());

        return toDto(saved);
    }

    @Override
    @Transactional
    public JobAlertDto updateAlert(Long userId, Long alertId, JobAlertDto request) {
        JobAlert alert = getOwnedAlert(userId, alertId);

        if (request != null) {
            if (request.getTitle() != null && !request.getTitle().trim().isEmpty()) {
                alert.setTitle(request.getTitle().trim());
            }
            if (request.getLocation() != null) {
                alert.setLocation(request.getLocation().trim());
            }
            if (request.getQuery() != null) {
                alert.setQuery(request.getQuery().trim());
            }
            if (request.getDepartment() != null) {
                alert.setDepartment(request.getDepartment().trim());
            }
            if (request.getWorkplace() != null) {
                alert.setWorkplace(request.getWorkplace().trim());
            }
            if (request.getEmploymentType() != null) {
                alert.setEmploymentType(request.getEmploymentType().trim());
            }
            if (request.getExperienceLevel() != null) {
                alert.setExperienceLevel(request.getExperienceLevel().trim());
            }
            if (request.getSalaryMin() != null) {
                alert.setSalaryMin(request.getSalaryMin());
            }
            if (request.getSalaryMax() != null) {
                alert.setSalaryMax(request.getSalaryMax());
            }
            if (request.getCurrency() != null) {
                alert.setCurrency(request.getCurrency().trim());
            }
            if (request.getSkills() != null) {
                alert.setSkills(request.getSkills().trim());
            }
            if (request.getFrequency() != null) {
                String freq = request.getFrequency().trim().toLowerCase();
                if (List.of("immediate", "daily", "weekly").contains(freq)) {
                    alert.setFrequency(freq);
                }
            }
            if (request.getNotificationType() != null) {
                alert.setNotificationType(request.getNotificationType().trim());
            }
            if (request.getStatus() != null) {
                alert.setStatus(request.getStatus().trim().toUpperCase());
            }
        }

        JobAlert updated = jobAlertRepository.save(alert);
        log.info("User {} updated job alert ID {}", userId, alertId);

        return toDto(updated);
    }

    @Override
    @Transactional
    public void deleteAlert(Long userId, Long alertId) {
        JobAlert alert = getOwnedAlert(userId, alertId);
        jobAlertRepository.delete(alert);
        log.info("User {} deleted job alert ID {}", userId, alertId);
    }

    @Override
    @Transactional
    public JobAlertEvaluationResultDto evaluateAlert(Long alertId, Long requestingUserId) {
        JobAlert alert = jobAlertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("JobAlert", "id", alertId));

        if (requestingUserId != null && !Objects.equals(alert.getUser().getId(), requestingUserId)) {
            log.warn("IDOR attempt: User {} tried to evaluate alert {} belonging to {}", requestingUserId, alertId, alert.getUser().getId());
            throw new AccessDeniedException("You do not have permission to evaluate this alert");
        }

        return executeAlertEvaluation(alert);
    }

    @Override
    @Transactional
    public int evaluateAllActiveAlerts() {
        List<JobAlert> activeAlerts = jobAlertRepository.findByStatus("ACTIVE");
        int count = 0;
        for (JobAlert alert : activeAlerts) {
            try {
                executeAlertEvaluation(alert);
                count++;
            } catch (Exception ex) {
                log.error("Failed to evaluate job alert ID {}: {}", alert.getId(), ex.getMessage(), ex);
            }
        }
        log.info("Completed scheduled evaluation of {} active job alerts", count);
        return count;
    }

    private JobAlertEvaluationResultDto executeAlertEvaluation(JobAlert alert) {
        LocalDateTime now = LocalDateTime.now();
        Long recipientUserId = alert.getUser().getId();

        // Construct canonical JobSearchCriteria
        String effectiveQuery = alert.getQuery() != null && !alert.getQuery().isBlank()
                ? alert.getQuery()
                : alert.getTitle();

        List<String> workplaces = alert.getWorkplace() != null && !alert.getWorkplace().isBlank()
                ? List.of(alert.getWorkplace())
                : null;

        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .query(effectiveQuery)
                .location(alert.getLocation())
                .department(alert.getDepartment())
                .workplace(workplaces)
                .employmentType(alert.getEmploymentType())
                .experienceLevel(alert.getExperienceLevel())
                .salaryMin(alert.getSalaryMin())
                .salaryMax(alert.getSalaryMax())
                .currency(alert.getCurrency() != null ? alert.getCurrency() : "INR")
                .status("ACTIVE")
                .page(0)
                .size(20)
                .build();

        PageResponse<JobSearchResultDto> searchResponse = jobSearchService.searchJobs(criteria, recipientUserId);
        List<JobSearchResultDto> candidates = searchResponse != null && searchResponse.getContent() != null
                ? searchResponse.getContent()
                : Collections.emptyList();

        List<Long> matchedIds = new ArrayList<>();
        int newMatches = 0;

        for (JobSearchResultDto job : candidates) {
            if (job.getId() == null) continue;
            matchedIds.add(job.getId());

            String idempotencyKey = "alert-" + alert.getId() + "-job-" + job.getId();

            if (jobAlertDeliveryRepository.existsByIdempotencyKey(idempotencyKey)) {
                log.debug("Job {} already notified for alert {}, skipping deduplicated delivery", job.getId(), alert.getId());
                continue;
            }

            // Persist delivery record first to guarantee deduplication
            try {
                jobAlertDeliveryRepository.save(JobAlertDelivery.builder()
                        .alertId(alert.getId())
                        .jobId(job.getId())
                        .userId(recipientUserId)
                        .idempotencyKey(idempotencyKey)
                        .deliveredAt(now)
                        .build());
            } catch (Exception ex) {
                log.debug("Concurrent delivery record collision caught: {}", ex.getMessage());
                continue;
            }

            // Dispatch notification through canonical NotificationService
            try {
                String jobTitle = job.getTitle() != null ? job.getTitle() : "New Opportunity";
                String comp = job.getCompany() != null ? job.getCompany() : "Hiring Company";
                String loc = job.getLocation() != null ? job.getLocation() : "Remote";

                CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                        .userId(recipientUserId)
                        .type(NotificationType.JOB_ALERT)
                        .title("Job Alert Match: " + jobTitle)
                        .message("New listing matching your alert '" + alert.getTitle() + "': " + jobTitle + " at " + comp + " (" + loc + ")")
                        .relatedResourceType(RelatedResourceType.JOB)
                        .relatedResourceId(job.getId())
                        .idempotencyKey(idempotencyKey)
                        .build();

                notificationService.createNotification(cmd);
                newMatches++;
                log.info("Dispatched job alert notification to user {} for job {} (alert ID: {})", recipientUserId, job.getId(), alert.getId());
            } catch (Exception ex) {
                log.warn("Failed to create notification for alert {} and job {}: {}", alert.getId(), job.getId(), ex.getMessage());
            }
        }

        alert.setLastEvaluatedAt(now);
        if (newMatches > 0) {
            alert.setLastNotifiedAt(now);
        }
        jobAlertRepository.save(alert);

        return JobAlertEvaluationResultDto.builder()
                .alertId(alert.getId())
                .jobsEvaluated(candidates.size())
                .newMatchesDelivered(newMatches)
                .matchingJobIds(matchedIds)
                .evaluatedAt(now)
                .build();
    }

    private JobAlert getOwnedAlert(Long userId, Long alertId) {
        if (userId == null || alertId == null) {
            throw new IllegalArgumentException("User ID and Alert ID must not be null");
        }

        JobAlert alert = jobAlertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("JobAlert", "id", alertId));

        if (!Objects.equals(alert.getUser().getId(), userId)) {
            log.warn("IDOR attempt: User {} tried to access alert {} belonging to {}", userId, alertId, alert.getUser().getId());
            throw new AccessDeniedException("You do not have permission to access this alert");
        }

        return alert;
    }

    private JobAlertDto toDto(JobAlert a) {
        return JobAlertDto.builder()
                .id(a.getId())
                .title(a.getTitle())
                .location(a.getLocation())
                .query(a.getQuery())
                .department(a.getDepartment())
                .workplace(a.getWorkplace())
                .employmentType(a.getEmploymentType())
                .experienceLevel(a.getExperienceLevel())
                .salaryMin(a.getSalaryMin())
                .salaryMax(a.getSalaryMax())
                .currency(a.getCurrency())
                .skills(a.getSkills())
                .frequency(a.getFrequency())
                .notificationType(a.getNotificationType())
                .status(a.getStatus())
                .lastEvaluatedAt(a.getLastEvaluatedAt())
                .lastNotifiedAt(a.getLastNotifiedAt())
                .createdAt(a.getCreatedAt())
                .build();
    }
}
