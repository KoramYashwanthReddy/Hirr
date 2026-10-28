package com.hyrrapp.modules.jobs.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.jobs.dto.JobFeedbackDto;
import com.hyrrapp.modules.jobs.dto.JobFeedbackRequest;
import com.hyrrapp.modules.jobs.entity.JobFeedback;
import com.hyrrapp.modules.jobs.repository.JobFeedbackRepository;
import com.hyrrapp.modules.jobs.service.JobFeedbackService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.ModerationReport;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.ModerationReportRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobFeedbackServiceImpl implements JobFeedbackService {

    private final JobFeedbackRepository jobFeedbackRepository;
    private final JobPostingRepository jobPostingRepository;
    private final ModerationReportRepository moderationReportRepository;

    @Override
    @Transactional
    public JobFeedbackDto submitFeedback(Long userId, String userEmail, Long jobId, JobFeedbackRequest request) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID must not be null");
        }
        if (request == null || request.getCategory() == null) {
            throw new BadRequestException("Feedback category is required");
        }

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));

        // Abuse prevention: Limit reports to 10 per hour per user
        LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
        long recentReports = jobFeedbackRepository.countByUserIdAndCreatedAtAfter(userId, oneHourAgo);
        if (recentReports >= 10) {
            throw new BadRequestException("Feedback rate limit exceeded. Please try again later.");
        }

        String msg = request.getMessage() != null ? request.getMessage().trim() : null;
        if (msg != null && msg.length() > 2000) {
            throw new BadRequestException("Feedback message must not exceed 2000 characters");
        }

        JobFeedback feedback = JobFeedback.builder()
                .userId(userId)
                .jobId(jobId)
                .category(request.getCategory())
                .message(msg)
                .status("PENDING")
                .build();

        JobFeedback saved = jobFeedbackRepository.save(feedback);
        log.info("User {} submitted structured feedback on job {} with category {}", userId, jobId, request.getCategory());

        // Cross-post to existing administrative ModerationReport queue
        try {
            String reportCode = "MOD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            String title = job.getTitle() != null ? job.getTitle() : "Job Posting #" + jobId;
            String reporterIdent = (userEmail != null && !userEmail.isBlank()) ? userEmail : "user-" + userId;

            ModerationReport report = ModerationReport.builder()
                    .reportCode(reportCode)
                    .targetType("JOB")
                    .targetId(jobId)
                    .targetTitle(title)
                    .reporter(reporterIdent)
                    .reason(request.getCategory().name())
                    .details(msg != null ? msg : "Structured user feedback report")
                    .status("PENDING")
                    .build();

            moderationReportRepository.save(report);
            log.info("Created ModerationReport {} for job {} from feedback", reportCode, jobId);
        } catch (Exception ex) {
            log.warn("Failed to bridge JobFeedback to ModerationReport: {}", ex.getMessage());
        }

        return JobFeedbackDto.builder()
                .id(saved.getId())
                .jobId(saved.getJobId())
                .userId(saved.getUserId())
                .category(saved.getCategory())
                .message(saved.getMessage())
                .status(saved.getStatus())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobFeedbackDto> getMyFeedbackForJob(Long userId, Long jobId) {
        if (userId == null || jobId == null) {
            throw new IllegalArgumentException("User ID and Job ID must not be null");
        }

        return jobFeedbackRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .filter(f -> f.getJobId().equals(jobId))
                .map(f -> JobFeedbackDto.builder()
                        .id(f.getId())
                        .jobId(f.getJobId())
                        .userId(f.getUserId())
                        .category(f.getCategory())
                        .message(f.getMessage())
                        .status(f.getStatus())
                        .createdAt(f.getCreatedAt())
                        .build())
                .toList();
    }
}
