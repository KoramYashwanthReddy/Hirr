package com.hyrrapp.modules.jobs.bulk.service.impl;

import com.hyrrapp.modules.jobs.bulk.enums.DuplicateMatchLevel;
import com.hyrrapp.modules.jobs.bulk.service.JobDuplicateDetectionService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class JobDuplicateDetectionServiceImpl implements JobDuplicateDetectionService {

    private final JobPostingRepository jobPostingRepository;

    private static final Set<String> ACTIVE_AND_PENDING_STATUSES = Set.of(
            "ACTIVE", "PUBLISHED", "PENDING_APPROVAL", "DRAFT", "PAUSED", "SCHEDULED"
    );

    @Override
    public String normalizeTitle(String title) {
        if (title == null) return "";
        return title.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    @Override
    public String normalizeLocation(String location) {
        if (location == null) return "";
        return location.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String normalizeEmploymentType(String employmentType) {
        if (employmentType == null || employmentType.isBlank()) return "full-time";
        String lower = employmentType.toLowerCase(Locale.ROOT).trim();
        if (lower.contains("full")) return "full-time";
        if (lower.contains("part")) return "part-time";
        if (lower.contains("contract")) return "contract";
        if (lower.contains("intern")) return "internship";
        if (lower.contains("free") || lower.contains("gig")) return "freelance";
        return lower;
    }

    @Override
    public String generateFingerprint(String title, String location, String employmentType) {
        return normalizeTitle(title) + "::" + normalizeLocation(location) + "::" + normalizeEmploymentType(employmentType);
    }

    @Override
    @Transactional(readOnly = true)
    public DuplicateCheckResult checkDuplicate(
            int rowNumber,
            String title,
            String location,
            String employmentType,
            Long companyId,
            Long userId,
            Map<String, Integer> seenBatchFingerprints
    ) {
        String normalizedTitle = normalizeTitle(title);
        String normalizedLocation = normalizeLocation(location);
        String normalizedEmp = normalizeEmploymentType(employmentType);
        String currentFingerprint = normalizedTitle + "::" + normalizedLocation + "::" + normalizedEmp;

        // 1. Check Exact Batch Duplicate
        if (seenBatchFingerprints != null && seenBatchFingerprints.containsKey(currentFingerprint)) {
            int previousRow = seenBatchFingerprints.get(currentFingerprint);
            return new DuplicateCheckResult(
                    DuplicateMatchLevel.EXACT_BATCH_DUPLICATE,
                    String.format("Exact duplicate of row #%d in this import file with identical title, location, and employment type", previousRow),
                    previousRow,
                    null
            );
        }

        // 2. Query Existing Jobs in DB within Tenant/Poster Scope
        List<JobPosting> existingJobs = Collections.emptyList();
        if (companyId != null) {
            existingJobs = jobPostingRepository.findByCompanyId(companyId);
        } else if (userId != null) {
            existingJobs = jobPostingRepository.findByUserId(userId, org.springframework.data.domain.Pageable.unpaged()).getContent();
        }

        for (JobPosting existing : existingJobs) {
            if (existing.getStatus() != null && !ACTIVE_AND_PENDING_STATUSES.contains(existing.getStatus().toUpperCase(Locale.ROOT))) {
                continue; // Ignore closed/archived/deleted jobs
            }

            String existingNormTitle = normalizeTitle(existing.getTitle());
            if (existingNormTitle.equals(normalizedTitle)) {
                String existingNormLoc = normalizeLocation(existing.getLocation());
                String existingNormEmp = normalizeEmploymentType(existing.getEmploymentType());

                if (existingNormLoc.equals(normalizedLocation) && existingNormEmp.equals(normalizedEmp)) {
                    return new DuplicateCheckResult(
                            DuplicateMatchLevel.EXISTING_JOB_DUPLICATE,
                            String.format("Duplicate of active/existing job #%d ('%s' in '%s', status: %s)",
                                    existing.getId(), existing.getTitle(), existing.getLocation(), existing.getStatus()),
                            null,
                            existing.getId()
                    );
                } else {
                    // Same title, but different location or employment type -> Informational warning
                    return new DuplicateCheckResult(
                            DuplicateMatchLevel.SIMILAR_SUSPICIOUS,
                            String.format("Similar vacancy exists: job #%d ('%s' in '%s', employment type: %s)",
                                    existing.getId(), existing.getTitle(), existing.getLocation(), existing.getEmploymentType()),
                            null,
                            existing.getId()
                    );
                }
            }
        }

        return new DuplicateCheckResult(DuplicateMatchLevel.NONE, null, null, null);
    }
}
