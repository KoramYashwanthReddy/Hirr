package com.hyrrapp.modules.jobs.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.jobs.dto.JobStarStatusResponse;
import com.hyrrapp.modules.jobs.dto.JobStarredItemDto;
import com.hyrrapp.modules.jobs.entity.JobStar;
import com.hyrrapp.modules.jobs.repository.JobStarRepository;
import com.hyrrapp.modules.jobs.service.JobStarService;
import com.hyrrapp.modules.recommendation.entity.UserSavedJob;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobStarServiceImpl implements JobStarService {

    private final JobStarRepository jobStarRepository;
    private final JobPostingRepository jobPostingRepository;
    private final UserSavedJobRepository userSavedJobRepository;
    private final ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    private final java.util.concurrent.ConcurrentHashMap<String, Object> starLocks = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    @Transactional
    public JobStarStatusResponse starJob(Long userId, Long jobId) {
        if (userId == null || jobId == null) {
            throw new IllegalArgumentException("User ID and Job ID must not be null");
        }

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));

        JobStar star;
        Object lock = starLocks.computeIfAbsent(userId + ":" + jobId, k -> new Object());
        synchronized (lock) {
            Optional<JobStar> existing = jobStarRepository.findByUserIdAndJobId(userId, jobId);
            if (existing.isPresent()) {
                star = existing.get();
                log.debug("Job {} is already starred by user {}", jobId, userId);
            } else {
                LocalDateTime now = LocalDateTime.now();
                star = jobStarRepository.save(JobStar.builder().userId(userId).jobId(jobId).createdAt(now).build());
                jobPostingRepository.incrementSavedCount(jobId);
                log.info("User {} starred job {}", userId, jobId);
                invalidateCaches(job.getCompanyId(), jobId, userId);
            }
        }

        // Backward compatibility sync with UserSavedJob
        try {
            if (!userSavedJobRepository.existsByUserIdAndJobId(userId, jobId)) {
                userSavedJobRepository.save(UserSavedJob.builder()
                        .userId(userId)
                        .jobId(jobId)
                        .createdAt(LocalDateTime.now())
                        .build());
            }
        } catch (Exception ex) {
            log.debug("Legacy saved job sync ignored duplicate: {}", ex.getMessage());
        }

        long totalStars = jobStarRepository.countByJobId(jobId);

        return JobStarStatusResponse.builder()
                .jobId(jobId)
                .starred(true)
                .totalStars(totalStars)
                .starredAt(star.getCreatedAt())
                .build();
    }

    @Override
    @Transactional
    public JobStarStatusResponse unstarJob(Long userId, Long jobId) {
        if (userId == null || jobId == null) {
            throw new IllegalArgumentException("User ID and Job ID must not be null");
        }

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));

        int deleted = jobStarRepository.deleteByUserIdAndJobId(userId, jobId);
        if (deleted > 0) {
            jobPostingRepository.decrementSavedCount(jobId);
            log.info("User {} unstarred job {}", userId, jobId);
            invalidateCaches(job.getCompanyId(), jobId, userId);
        } else {
            log.debug("User {} had not starred job {}, count unchanged", userId, jobId);
        }

        try {
            userSavedJobRepository.deleteByUserIdAndJobId(userId, jobId);
        } catch (Exception ex) {
            log.debug("Legacy unsave ignored: {}", ex.getMessage());
        }

        long totalStars = jobStarRepository.countByJobId(jobId);

        return JobStarStatusResponse.builder()
                .jobId(jobId)
                .starred(false)
                .totalStars(totalStars)
                .starredAt(null)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public JobStarStatusResponse getStarStatus(Long userId, Long jobId) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID must not be null");
        }

        if (!jobPostingRepository.existsById(jobId)) {
            throw new ResourceNotFoundException("JobPosting", "id", jobId);
        }

        boolean starred = false;
        LocalDateTime starredAt = null;

        if (userId != null) {
            Optional<JobStar> star = jobStarRepository.findByUserIdAndJobId(userId, jobId);
            if (star.isPresent()) {
                starred = true;
                starredAt = star.get().getCreatedAt();
            }
        }

        long totalStars = jobStarRepository.countByJobId(jobId);

        return JobStarStatusResponse.builder()
                .jobId(jobId)
                .starred(starred)
                .totalStars(totalStars)
                .starredAt(starredAt)
                .build();
    }

    @Override
    @Transactional
    public long reconcileStarCount(Long jobId) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID must not be null");
        }
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));

        jobPostingRepository.reconcileSavedCount(jobId);
        long totalStars = jobStarRepository.countByJobId(jobId);
        invalidateCaches(job.getCompanyId(), jobId, null);
        log.info("Reconciled star count for job {} to {}", jobId, totalStars);
        return totalStars;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JobStarredItemDto> getStarredJobs(Long userId, Pageable pageable) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }

        Page<JobStar> starPage = jobStarRepository.findByUserId(userId, pageable);
        if (starPage.isEmpty()) {
            return new PageImpl<>(Collections.emptyList(), pageable, 0);
        }

        List<Long> jobIds = starPage.getContent().stream()
                .map(JobStar::getJobId)
                .toList();

        Map<Long, JobPosting> jobMap = jobPostingRepository.findAllById(jobIds).stream()
                .collect(Collectors.toMap(JobPosting::getId, j -> j));

        LocalDateTime now = LocalDateTime.now();

        List<JobStarredItemDto> items = starPage.getContent().stream()
                .map(star -> {
                    JobPosting job = jobMap.get(star.getJobId());
                    if (job == null) {
                        return JobStarredItemDto.builder()
                                .id(star.getId())
                                .jobId(star.getJobId())
                                .title("Opportunity No Longer Available")
                                .company("Unknown Company")
                                .status("REMOVED")
                                .isAvailable(false)
                                .isStarred(true)
                                .starCount(0)
                                .totalStars(0L)
                                .starredAt(star.getCreatedAt())
                                .build();
                    }

                    boolean isExpired = job.getExpiresAt() != null && job.getExpiresAt().isBefore(now);
                    boolean isPublished = "ACTIVE".equalsIgnoreCase(job.getStatus()) || "PUBLISHED".equalsIgnoreCase(job.getStatus());
                    boolean isAvailable = isPublished && !isExpired;

                    String salaryStr = formatSalary(job);
                    int starCount = job.getSavedCount() != null ? job.getSavedCount() : 0;

                    return JobStarredItemDto.builder()
                            .id(star.getId())
                            .jobId(job.getId())
                            .title(job.getTitle() != null ? job.getTitle() : "Untitled Position")
                            .company(job.getCompany() != null ? job.getCompany() : "Confidential Company")
                            .companyId(job.getCompanyId())
                            .location(job.getLocation() != null ? job.getLocation() : "Remote")
                            .workplaceType(job.getWorkplaceType() != null ? job.getWorkplaceType() : "On-site")
                            .employmentType(job.getEmploymentType() != null ? job.getEmploymentType() : "Full-time")
                            .salary(salaryStr)
                            .status(isExpired ? "EXPIRED" : (job.getStatus() != null ? job.getStatus() : "ACTIVE"))
                            .isAvailable(isAvailable)
                            .isStarred(true)
                            .starCount(starCount)
                            .totalStars((long) starCount)
                            .starredAt(star.getCreatedAt())
                            .jobCreatedAt(job.getCreatedAt())
                            .build();
                })
                .toList();

        return new PageImpl<>(items, pageable, starPage.getTotalElements());
    }

    private void invalidateCaches(Long companyId, Long jobId, Long userId) {
        if (cacheInvalidationServiceProvider != null) {
            CacheInvalidationService service = cacheInvalidationServiceProvider.getIfAvailable();
            if (service != null) {
                try {
                    service.invalidateJobCache(companyId, jobId);
                    if (userId != null) {
                        service.invalidateJobRecommendations(userId);
                    }
                } catch (Exception ex) {
                    log.debug("Cache invalidation error: {}", ex.getMessage());
                }
            }
        }
    }

    private String formatSalary(JobPosting job) {
        if (job.getSalaryMin() != null && job.getSalaryMax() != null) {
            String curr = job.getCurrency() != null ? job.getCurrency() : "INR";
            return curr + " " + job.getSalaryMin().intValue() + " - " + job.getSalaryMax().intValue();
        } else if (job.getSalaryMin() != null) {
            String curr = job.getCurrency() != null ? job.getCurrency() : "INR";
            return "From " + curr + " " + job.getSalaryMin().intValue();
        } else if (job.getSalaryRange() != null && !job.getSalaryRange().isBlank()) {
            return job.getSalaryRange();
        }
        return "Not disclosed";
    }
}
