package com.hyrrapp.modules.jobs.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.jobs.dto.CreateJobCollectionRequest;
import com.hyrrapp.modules.jobs.dto.JobCollectionDto;
import com.hyrrapp.modules.jobs.dto.JobStarredItemDto;
import com.hyrrapp.modules.jobs.dto.UpdateJobCollectionRequest;
import com.hyrrapp.modules.jobs.entity.JobCollection;
import com.hyrrapp.modules.jobs.entity.JobCollectionItem;
import com.hyrrapp.modules.jobs.repository.JobCollectionItemRepository;
import com.hyrrapp.modules.jobs.repository.JobCollectionRepository;
import com.hyrrapp.modules.jobs.service.JobCollectionService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobCollectionServiceImpl implements JobCollectionService {

    private final JobCollectionRepository jobCollectionRepository;
    private final JobCollectionItemRepository jobCollectionItemRepository;
    private final JobPostingRepository jobPostingRepository;

    @Override
    @Transactional
    public JobCollectionDto createCollection(Long userId, CreateJobCollectionRequest request) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }
        if (request == null || request.getName() == null || request.getName().trim().isEmpty()) {
            throw new BadRequestException("Collection name is required");
        }

        String name = request.getName().trim();
        if (jobCollectionRepository.existsByUserIdAndNameIgnoreCase(userId, name)) {
            throw new BadRequestException("You already have a collection named '" + name + "'");
        }

        String color = request.getColor() != null && !request.getColor().isBlank()
                ? request.getColor().trim() : "#2563eb";

        JobCollection collection = JobCollection.builder()
                .userId(userId)
                .name(name)
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .color(color)
                .build();

        JobCollection saved = jobCollectionRepository.save(collection);
        log.info("User {} created job collection '{}' (ID: {})", userId, name, saved.getId());

        return toDto(saved, 0, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobCollectionDto> getUserCollections(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }

        List<JobCollection> collections = jobCollectionRepository.findByUserIdOrderByCreatedAtDesc(userId);
        return collections.stream()
                .map(col -> {
                    long count = jobCollectionItemRepository.countByCollectionId(col.getId());
                    return toDto(col, count, null);
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public JobCollectionDto getCollectionDetails(Long userId, Long collectionId) {
        JobCollection collection = getOwnedCollection(userId, collectionId);
        long count = jobCollectionItemRepository.countByCollectionId(collection.getId());
        return toDto(collection, count, null);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JobStarredItemDto> getCollectionJobs(Long userId, Long collectionId, Pageable pageable) {
        JobCollection collection = getOwnedCollection(userId, collectionId);

        Page<JobCollectionItem> itemPage = jobCollectionItemRepository.findByCollectionIdOrderByAddedAtDesc(collection.getId(), pageable);
        if (itemPage.isEmpty()) {
            return new PageImpl<>(Collections.emptyList(), pageable, 0);
        }

        List<Long> jobIds = itemPage.getContent().stream()
                .map(JobCollectionItem::getJobId)
                .toList();

        Map<Long, JobPosting> jobMap = jobPostingRepository.findAllById(jobIds).stream()
                .collect(Collectors.toMap(JobPosting::getId, j -> j));

        LocalDateTime now = LocalDateTime.now();

        List<JobStarredItemDto> items = itemPage.getContent().stream()
                .map(item -> {
                    JobPosting job = jobMap.get(item.getJobId());
                    if (job == null) {
                        return JobStarredItemDto.builder()
                                .id(item.getId())
                                .jobId(item.getJobId())
                                .title("Opportunity No Longer Available")
                                .company("Unknown Company")
                                .status("REMOVED")
                                .isAvailable(false)
                                .starredAt(item.getAddedAt())
                                .build();
                    }

                    boolean isExpired = job.getExpiresAt() != null && job.getExpiresAt().isBefore(now);
                    boolean isPublished = "ACTIVE".equalsIgnoreCase(job.getStatus()) || "PUBLISHED".equalsIgnoreCase(job.getStatus());
                    boolean isAvailable = isPublished && !isExpired;

                    String salaryStr = formatSalary(job);

                    return JobStarredItemDto.builder()
                            .id(item.getId())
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
                            .starredAt(item.getAddedAt())
                            .jobCreatedAt(job.getCreatedAt())
                            .build();
                })
                .toList();

        return new PageImpl<>(items, pageable, itemPage.getTotalElements());
    }

    @Override
    @Transactional
    public JobCollectionDto updateCollection(Long userId, Long collectionId, UpdateJobCollectionRequest request) {
        JobCollection collection = getOwnedCollection(userId, collectionId);

        if (request != null) {
            if (request.getName() != null && !request.getName().trim().isEmpty()) {
                String newName = request.getName().trim();
                if (!newName.equalsIgnoreCase(collection.getName())
                        && jobCollectionRepository.existsByUserIdAndNameIgnoreCase(userId, newName)) {
                    throw new BadRequestException("You already have a collection named '" + newName + "'");
                }
                collection.setName(newName);
            }
            if (request.getDescription() != null) {
                collection.setDescription(request.getDescription().trim());
            }
            if (request.getColor() != null && !request.getColor().isBlank()) {
                collection.setColor(request.getColor().trim());
            }
        }

        JobCollection saved = jobCollectionRepository.save(collection);
        long count = jobCollectionItemRepository.countByCollectionId(saved.getId());
        log.info("User {} updated job collection ID {}", userId, collectionId);

        return toDto(saved, count, null);
    }

    @Override
    @Transactional
    public void deleteCollection(Long userId, Long collectionId) {
        JobCollection collection = getOwnedCollection(userId, collectionId);

        // Deleting collection deletes collection items, but preserves underlying stars!
        jobCollectionItemRepository.deleteByCollectionId(collection.getId());
        jobCollectionRepository.delete(collection);
        log.info("User {} deleted job collection ID {}", userId, collectionId);
    }

    @Override
    @Transactional
    public void addJobToCollection(Long userId, Long collectionId, Long jobId) {
        JobCollection collection = getOwnedCollection(userId, collectionId);

        if (!jobPostingRepository.existsById(jobId)) {
            throw new ResourceNotFoundException("JobPosting", "id", jobId);
        }

        if (!jobCollectionItemRepository.existsByCollectionIdAndJobId(collection.getId(), jobId)) {
            jobCollectionItemRepository.save(JobCollectionItem.builder()
                    .collectionId(collection.getId())
                    .jobId(jobId)
                    .addedAt(LocalDateTime.now())
                    .build());
            log.info("Added job {} to collection {} for user {}", jobId, collectionId, userId);
        }
    }

    @Override
    @Transactional
    public void removeJobFromCollection(Long userId, Long collectionId, Long jobId) {
        JobCollection collection = getOwnedCollection(userId, collectionId);
        jobCollectionItemRepository.deleteByCollectionIdAndJobId(collection.getId(), jobId);
        log.info("Removed job {} from collection {} for user {}", jobId, collectionId, userId);
    }

    private JobCollection getOwnedCollection(Long userId, Long collectionId) {
        if (userId == null || collectionId == null) {
            throw new IllegalArgumentException("User ID and Collection ID must not be null");
        }

        JobCollection collection = jobCollectionRepository.findById(collectionId)
                .orElseThrow(() -> new ResourceNotFoundException("JobCollection", "id", collectionId));

        if (!Objects.equals(collection.getUserId(), userId)) {
            log.warn("IDOR attempt: User {} attempted to access collection {} owned by {}", userId, collectionId, collection.getUserId());
            throw new AccessDeniedException("You do not have permission to access this collection");
        }

        return collection;
    }

    private JobCollectionDto toDto(JobCollection entity, long itemCount, List<JobStarredItemDto> jobs) {
        return JobCollectionDto.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .name(entity.getName())
                .description(entity.getDescription())
                .color(entity.getColor())
                .itemCount(itemCount)
                .jobs(jobs)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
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
