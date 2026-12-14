package com.hyrrapp.modules.search.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.jobs.repository.JobStarRepository;
import com.hyrrapp.modules.recommendation.entity.UserSavedJob;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.dto.JobSearchFilterSummaryDto;
import com.hyrrapp.modules.search.dto.JobSearchFilterSummaryDto.FacetCountDto;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.dto.JobSearchResultDto.JobBadgeDto;
import com.hyrrapp.modules.search.dto.JobSearchSuggestionDto;
import com.hyrrapp.modules.search.service.JobSearchService;
import com.hyrrapp.modules.search.specification.JobSearchSpecification;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobSearchServiceImpl implements JobSearchService {

    private final JobPostingRepository jobPostingRepository;
    private final UserSavedJobRepository userSavedJobRepository;

    @Autowired(required = false)
    private JobApplicationRepository jobApplicationRepository;

    @Autowired(required = false)
    private JobStarRepository jobStarRepository;

    @Autowired(required = false)
    private com.hyrrapp.modules.jobs.quality.JobQualityEvaluationService jobQualityEvaluationService;

    @Autowired(required = false)
    private com.hyrrapp.modules.jobs.trust.TrustConsistencyValidationService trustConsistencyValidationService;

    @Autowired(required = false)
    private com.hyrrapp.modules.jobs.compensation.JobCompensationService jobCompensationService;

    @Autowired(required = false)
    private com.hyrrapp.modules.jobs.workplace.JobWorkplaceService jobWorkplaceService;

    @Autowired(required = false)
    private com.hyrrapp.modules.jobs.requirements.JobRequirementsService jobRequirementsService;

    @Autowired(required = false)
    private com.hyrrapp.modules.jobs.information.JobInformationHandlingService jobInformationHandlingService;

    @Autowired(required = false)
    private com.hyrrapp.modules.candidate.matching.CanonicalCandidateJobMatchingService canonicalCandidateJobMatchingService;

    @Autowired(required = false)
    private com.hyrrapp.modules.superadmin.repository.CompanyRepository companyRepository;

    @Autowired(required = false)
    private com.hyrrapp.modules.company.repository.CompanyVerificationRepository companyVerificationRepository;

    @Autowired(required = false)
    private com.hyrrapp.modules.jobs.responsiveness.service.JobResponsivenessSignalService jobResponsivenessSignalService;

    // Resilient in-memory cache fallback for high-concurrency filter counts
    private final Map<String, CacheEntry<JobSearchFilterSummaryDto>> inMemoryFilterCache = new ConcurrentHashMap<>();

    private static class CacheEntry<T> {
        final T data;
        final long expiresAt;

        CacheEntry(T data, long ttlMillis) {
            this.data = data;
            this.expiresAt = System.currentTimeMillis() + ttlMillis;
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobSearchResultDto> searchJobs(JobSearchCriteria criteria, Long currentUserId) {
        if (criteria == null) {
            criteria = new JobSearchCriteria();
        }

        // Deep pagination bounding (Module 55 Optimization): Clamp page to 500 (max offset 25,000) to protect database from buffer cache thrashing and slow table scans
        int page = Math.min(500, Math.max(0, criteria.getPage()));
        int size = Math.min(50, Math.max(1, criteria.getSize() > 0 ? criteria.getSize() : 20));

        // Determine JPA sort
        String sortType = criteria.getEffectiveSort().toUpperCase();
        Sort jpaSort;
        switch (sortType) {
            case "NEWEST":
            case "MOST_RECENT":
            case "RECENT":
                jpaSort = Sort.by(Sort.Direction.DESC, "isFeatured")
                        .and(Sort.by(Sort.Direction.DESC, "createdAt"))
                        .and(Sort.by(Sort.Direction.DESC, "id"));
                break;
            case "OLDEST":
                jpaSort = Sort.by(Sort.Direction.ASC, "createdAt")
                        .and(Sort.by(Sort.Direction.ASC, "id"));
                break;
            case "SALARY_HIGH":
            case "SALARY_DESC":
                jpaSort = Sort.by(Sort.Direction.DESC, "salaryMax")
                        .and(Sort.by(Sort.Direction.DESC, "salaryMin"))
                        .and(Sort.by(Sort.Direction.DESC, "id"));
                break;
            case "SALARY_LOW":
            case "SALARY_ASC":
                jpaSort = Sort.by(Sort.Direction.ASC, "salaryMin")
                        .and(Sort.by(Sort.Direction.ASC, "salaryMax"))
                        .and(Sort.by(Sort.Direction.ASC, "id"));
                break;
            case "TITLE_ASC":
                jpaSort = Sort.by(Sort.Direction.ASC, "title")
                        .and(Sort.by(Sort.Direction.DESC, "id"));
                break;
            case "TITLE_DESC":
                jpaSort = Sort.by(Sort.Direction.DESC, "title")
                        .and(Sort.by(Sort.Direction.DESC, "id"));
                break;
            case "FEATURED":
            case "FEATURED_FIRST":
                jpaSort = Sort.by(Sort.Direction.DESC, "isFeatured")
                        .and(Sort.by(Sort.Direction.DESC, "createdAt"))
                        .and(Sort.by(Sort.Direction.DESC, "id"));
                break;
            case "APPLICANTS":
                jpaSort = Sort.by(Sort.Direction.DESC, "isFeatured")
                        .and(Sort.by(Sort.Direction.ASC, "applicationsCount"))
                        .and(Sort.by(Sort.Direction.DESC, "createdAt"))
                        .and(Sort.by(Sort.Direction.DESC, "id"));
                break;
            case "MATCH_SCORE":
                // Secondary fallback when match evaluation is candidate-specific
                jpaSort = Sort.by(Sort.Direction.DESC, "isFeatured")
                        .and(Sort.by(Sort.Direction.DESC, "createdAt"))
                        .and(Sort.by(Sort.Direction.DESC, "id"));
                break;
            case "RELEVANCE":
            default:
                jpaSort = Sort.by(Sort.Direction.DESC, "isFeatured")
                        .and(Sort.by(Sort.Direction.DESC, "createdAt"))
                        .and(Sort.by(Sort.Direction.DESC, "id"));
                break;
        }

        Pageable pageable = PageRequest.of(page, size, jpaSort);
        Specification<JobPosting> spec = JobSearchSpecification.build(criteria);

        Page<JobPosting> entityPage = jobPostingRepository.findListCards(spec, pageable);

        // Pre-fetch user's saved job IDs to avoid N+1 queries
        Set<Long> savedJobIds = new HashSet<>();
        if (currentUserId != null) {
            try {
                if (jobStarRepository != null) {
                    List<Long> starIds = jobStarRepository.findJobIdsByUserId(currentUserId);
                    if (starIds != null) savedJobIds.addAll(starIds);
                }
                List<Long> ids = userSavedJobRepository.findJobIdsByUserId(currentUserId);
                if (ids != null) savedJobIds.addAll(ids);
            } catch (Exception e) {
                log.debug("Could not pre-fetch saved job IDs for user {}: {}", currentUserId, e.getMessage());
            }
        }

        Set<Long> appliedJobIds = new HashSet<>();
        if (currentUserId != null && jobApplicationRepository != null) {
            try {
                List<Long> appIds = jobApplicationRepository.findAppliedJobIdsByUserId(currentUserId);
                if (appIds != null) appliedJobIds.addAll(appIds);
            } catch (Exception e) {
                log.debug("Could not pre-fetch applied job IDs for user {}: {}", currentUserId, e.getMessage());
            }
        }

        // Map and score results
        final String queryTerm = (criteria.getQuery() != null) ? criteria.getQuery().trim().toLowerCase() : "";
        final String[] queryTokens = !queryTerm.isBlank() ? queryTerm.split("\\s+") : new String[0];

        // Batch evaluate match results for candidate if authenticated (Zero N+1)
        final Map<Long, com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto> matchMap;
        if (currentUserId != null && canonicalCandidateJobMatchingService != null) {
            matchMap = canonicalCandidateJobMatchingService.batchEvaluateJobMatches(currentUserId, entityPage.getContent());
        } else {
            matchMap = Collections.emptyMap();
        }

        // Batch pre-fetch companies and verification records (Zero N+1)
        Set<Long> companyIds = entityPage.getContent().stream()
                .map(JobPosting::getCompanyId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        final Map<Long, com.hyrrapp.modules.superadmin.entity.Company> companyMap;
        if (!companyIds.isEmpty() && companyRepository != null) {
            Map<Long, com.hyrrapp.modules.superadmin.entity.Company> cMap = new HashMap<>();
            try {
                companyRepository.findAllById(companyIds).forEach(c -> {
                    if (c != null && c.getId() != null) cMap.put(c.getId(), c);
                });
            } catch (Exception ex) {
                log.debug("Could not batch fetch companies for search: {}", ex.getMessage());
            }
            companyMap = cMap;
        } else {
            companyMap = Collections.emptyMap();
        }

        final Map<Long, com.hyrrapp.modules.company.entity.CompanyVerification> verificationMap;
        if (!companyIds.isEmpty() && companyVerificationRepository != null) {
            Map<Long, com.hyrrapp.modules.company.entity.CompanyVerification> vMap = new HashMap<>();
            try {
                companyVerificationRepository.findByCompanyIdIn(companyIds).forEach(v -> {
                    if (v != null && v.getCompany() != null && v.getCompany().getId() != null) {
                        vMap.put(v.getCompany().getId(), v);
                    }
                });
            } catch (Exception ex) {
                log.debug("Could not batch fetch verifications for search: {}", ex.getMessage());
            }
            verificationMap = vMap;
        } else {
            verificationMap = Collections.emptyMap();
        }

        List<JobSearchResultDto> dtoList = entityPage.getContent().stream()
                .map(job -> {
                    int score = computeRelevanceScore(job, queryTokens);
                    boolean isSaved = savedJobIds.contains(job.getId());
                    com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto matchDto = matchMap.get(job.getId());
                    com.hyrrapp.modules.superadmin.entity.Company company = (job.getCompanyId() != null) ? companyMap.get(job.getCompanyId()) : null;
                    com.hyrrapp.modules.company.entity.CompanyVerification verification = (job.getCompanyId() != null) ? verificationMap.get(job.getCompanyId()) : null;
                    boolean hasApplied = appliedJobIds.contains(job.getId());
                    return mapToDto(job, score, isSaved, hasApplied, matchDto, company, verification);
                })
                .collect(Collectors.toList());

        // Re-rank in-memory if sorting by RELEVANCE or MATCH_SCORE
        if ("RELEVANCE".equals(sortType) && queryTokens.length > 0) {
            dtoList.sort(Comparator
                    .comparing(JobSearchResultDto::getIsFeatured, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparingInt(JobSearchResultDto::getRelevanceScore).reversed()
                    .thenComparing(JobSearchResultDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(JobSearchResultDto::getId, Comparator.nullsLast(Comparator.reverseOrder()))
            );
        } else if ("MATCH_SCORE".equals(sortType)) {
            dtoList.sort(Comparator
                    .comparing(JobSearchResultDto::getIsFeatured, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing((JobSearchResultDto dto) -> dto.getMatchScore() != null ? dto.getMatchScore() : -1.0, Comparator.reverseOrder())
                    .thenComparing(JobSearchResultDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(JobSearchResultDto::getId, Comparator.nullsLast(Comparator.reverseOrder()))
            );
        }

        Page<JobSearchResultDto> resultPage = new PageImpl<>(dtoList, pageable, entityPage.getTotalElements());
        return PageResponse.of(resultPage);
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = "job_search_filters", key = "#companyId != null ? #companyId : 'all'", unless = "#result == null")
    public JobSearchFilterSummaryDto getFilterSummary(Long companyId) {
        String cacheKey = (companyId != null) ? "company_" + companyId : "all";
        CacheEntry<JobSearchFilterSummaryDto> entry = inMemoryFilterCache.get(cacheKey);
        if (entry != null && !entry.isExpired()) {
            return entry.data;
        }

        List<JobPosting> activeJobs;
        if (companyId != null) {
            activeJobs = jobPostingRepository.findByCompanyId(companyId).stream()
                    .filter(j -> j.getStatus() == null || "ACTIVE".equalsIgnoreCase(j.getStatus()))
                    .collect(Collectors.toList());
        } else {
            activeJobs = jobPostingRepository.findActiveJobs();
        }

        long total = activeJobs.size();

        Map<String, Long> workplaceCounts = new HashMap<>();
        workplaceCounts.put("Remote", 0L);
        workplaceCounts.put("Hybrid", 0L);
        workplaceCounts.put("On-site", 0L);

        Map<String, Long> expLevelCounts = new HashMap<>();
        expLevelCounts.put("Entry-level", 0L);
        expLevelCounts.put("Mid-Senior level", 0L);
        expLevelCounts.put("Lead / Staff", 0L);
        expLevelCounts.put("Director / Executive", 0L);

        Map<String, Long> empTypeCounts = new HashMap<>();
        empTypeCounts.put("Full-time", 0L);
        empTypeCounts.put("Part-time", 0L);
        empTypeCounts.put("Contract", 0L);
        empTypeCounts.put("Internship", 0L);

        Map<String, Long> deptCounts = new HashMap<>();
        Map<String, Long> locCounts = new HashMap<>();
        Map<String, Long> skillCounts = new HashMap<>();

        for (JobPosting j : activeJobs) {
            // Workplace
            String wp = extractWorkplaceType(j.getLocation(), j.getTitle());
            workplaceCounts.put(wp, workplaceCounts.getOrDefault(wp, 0L) + 1);

            // Experience
            String exp = extractExperienceLevel(j.getExperienceLevel(), j.getTitle());
            expLevelCounts.put(exp, expLevelCounts.getOrDefault(exp, 0L) + 1);

            // Employment Type
            if (j.getEmploymentType() != null && !j.getEmploymentType().isBlank()) {
                String et = j.getEmploymentType().trim();
                empTypeCounts.put(et, empTypeCounts.getOrDefault(et, 0L) + 1);
            }

            // Department
            if (j.getDepartment() != null && !j.getDepartment().isBlank()) {
                String d = j.getDepartment().trim();
                deptCounts.put(d, deptCounts.getOrDefault(d, 0L) + 1);
            }

            // Location
            if (j.getLocation() != null && !j.getLocation().isBlank()) {
                String loc = j.getLocation().trim();
                locCounts.put(loc, locCounts.getOrDefault(loc, 0L) + 1);
            }

            // Skills
            if (j.getSkills() != null && !j.getSkills().isBlank()) {
                String[] sks = j.getSkills().split("[,;|/]");
                for (String sk : sks) {
                    String trimmed = sk.trim();
                    if (!trimmed.isBlank()) {
                        skillCounts.put(trimmed, skillCounts.getOrDefault(trimmed, 0L) + 1);
                    }
                }
            }
        }

        List<FacetCountDto> topDepts = deptCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(e -> new FacetCountDto(e.getKey(), e.getValue()))
                .collect(Collectors.toList());

        List<FacetCountDto> topLocs = locCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(e -> new FacetCountDto(e.getKey(), e.getValue()))
                .collect(Collectors.toList());

        List<FacetCountDto> topSkills = skillCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(15)
                .map(e -> new FacetCountDto(e.getKey(), e.getValue()))
                .collect(Collectors.toList());

        JobSearchFilterSummaryDto summary = JobSearchFilterSummaryDto.builder()
                .totalActiveJobs(total)
                .workplaceCounts(workplaceCounts)
                .experienceLevelCounts(expLevelCounts)
                .employmentTypeCounts(empTypeCounts)
                .topDepartments(topDepts)
                .topLocations(topLocs)
                .topSkills(topSkills)
                .build();

        inMemoryFilterCache.put(cacheKey, new CacheEntry<>(summary, 600_000L)); // 10 minutes TTL
        return summary;
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobSearchSuggestionDto> getSuggestions(String query, int limit) {
        if (query == null || query.trim().length() < 2) {
            return Collections.emptyList();
        }

        String norm = query.trim().toLowerCase();
        int max = Math.min(20, Math.max(1, limit > 0 ? limit : 10));

        List<JobPosting> activeJobs = jobPostingRepository.findActiveJobs();
        Set<String> seen = new HashSet<>();
        List<JobSearchSuggestionDto> suggestions = new ArrayList<>();

        // 1. Title suggestions
        for (JobPosting j : activeJobs) {
            if (suggestions.size() >= max) break;
            if (j.getTitle() != null && j.getTitle().toLowerCase().contains(norm)) {
                String title = j.getTitle().trim();
                if (seen.add("TITLE:" + title.toLowerCase())) {
                    suggestions.add(JobSearchSuggestionDto.builder()
                            .text(title)
                            .type("TITLE")
                            .highlight(highlightMatch(title, norm))
                            .build());
                }
            }
        }

        // 2. Skills suggestions
        for (JobPosting j : activeJobs) {
            if (suggestions.size() >= max) break;
            if (j.getSkills() != null && j.getSkills().toLowerCase().contains(norm)) {
                String[] tokens = j.getSkills().split("[,;|/]");
                for (String token : tokens) {
                    String trimmed = token.trim();
                    if (trimmed.toLowerCase().contains(norm)) {
                        if (seen.add("SKILL:" + trimmed.toLowerCase())) {
                            suggestions.add(JobSearchSuggestionDto.builder()
                                    .text(trimmed)
                                    .type("SKILL")
                                    .highlight(highlightMatch(trimmed, norm))
                                    .build());
                            if (suggestions.size() >= max) break;
                        }
                    }
                }
            }
        }

        // 3. Company suggestions
        for (JobPosting j : activeJobs) {
            if (suggestions.size() >= max) break;
            if (j.getCompany() != null && j.getCompany().toLowerCase().contains(norm)) {
                String comp = j.getCompany().trim();
                if (seen.add("COMPANY:" + comp.toLowerCase())) {
                    suggestions.add(JobSearchSuggestionDto.builder()
                            .text(comp)
                            .type("COMPANY")
                            .highlight(highlightMatch(comp, norm))
                            .build());
                }
            }
        }

        // 4. Location suggestions
        for (JobPosting j : activeJobs) {
            if (suggestions.size() >= max) break;
            if (j.getLocation() != null && j.getLocation().toLowerCase().contains(norm)) {
                String loc = j.getLocation().trim();
                if (seen.add("LOCATION:" + loc.toLowerCase())) {
                    suggestions.add(JobSearchSuggestionDto.builder()
                            .text(loc)
                            .type("LOCATION")
                            .highlight(highlightMatch(loc, norm))
                            .build());
                }
            }
        }

        return suggestions;
    }

    @Override
    @Transactional(readOnly = true)
    public JobSearchResultDto getJobById(Long jobId, Long currentUserId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job posting not found with id: " + jobId));

        boolean isSaved = false;
        boolean hasApplied = false;
        if (currentUserId != null) {
            isSaved = userSavedJobRepository.existsByUserIdAndJobId(currentUserId, jobId)
                    || (jobStarRepository != null && jobStarRepository.existsByUserIdAndJobId(currentUserId, jobId));
            if (jobApplicationRepository != null) {
                try {
                    hasApplied = jobApplicationRepository.existsByJobIdAndUserId(jobId, currentUserId);
                } catch (Exception ex) {
                    log.debug("Could not check application status for job {} and user {}: {}", jobId, currentUserId, ex.getMessage());
                }
            }
        }

        com.hyrrapp.modules.superadmin.entity.Company company = null;
        com.hyrrapp.modules.company.entity.CompanyVerification verification = null;
        if (job.getCompanyId() != null) {
            if (companyRepository != null) {
                company = companyRepository.findById(job.getCompanyId()).orElse(null);
            }
            if (companyVerificationRepository != null) {
                verification = companyVerificationRepository.findByCompanyId(job.getCompanyId()).orElse(null);
            }
        }

        return mapToDto(job, 100, isSaved, hasApplied, null, company, verification);
    }

    @Override
    @Transactional
    public boolean saveJob(Long jobId, Long userId) {
        if (jobId == null || userId == null) return false;

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job posting not found with id: " + jobId));

        boolean alreadySaved = userSavedJobRepository.existsByUserIdAndJobId(userId, jobId);
        if (!alreadySaved) {
            UserSavedJob saved = UserSavedJob.builder()
                    .userId(userId)
                    .jobId(jobId)
                    .build();
            userSavedJobRepository.save(saved);
            jobPostingRepository.incrementSavedCount(jobId);
        }

        if (jobStarRepository != null) {
            try {
                if (!jobStarRepository.existsByUserIdAndJobId(userId, jobId)) {
                    com.hyrrapp.modules.jobs.entity.JobStar star = com.hyrrapp.modules.jobs.entity.JobStar.builder()
                            .userId(userId)
                            .jobId(jobId)
                            .createdAt(java.time.LocalDateTime.now())
                            .build();
                    jobStarRepository.save(star);
                }
            } catch (Exception ex) {
                log.debug("Could not sync jobStar on save: {}", ex.getMessage());
            }
        }

        return true;
    }

    @Override
    @Transactional
    public boolean unsaveJob(Long jobId, Long userId) {
        if (jobId == null || userId == null) return false;

        boolean removed = false;
        if (userSavedJobRepository != null) {
            try {
                if (userSavedJobRepository.existsByUserIdAndJobId(userId, jobId)) {
                    userSavedJobRepository.deleteByUserIdAndJobId(userId, jobId);
                    userSavedJobRepository.flush();
                    jobPostingRepository.decrementSavedCount(jobId);
                    removed = true;
                }
            } catch (Exception ex) {
                log.debug("Could not unsave from userSavedJobRepository: {}", ex.getMessage());
            }
        }

        if (jobStarRepository != null) {
            try {
                java.util.Optional<com.hyrrapp.modules.jobs.entity.JobStar> star = jobStarRepository.findByUserIdAndJobId(userId, jobId);
                if (star.isPresent()) {
                    jobStarRepository.delete(star.get());
                    jobStarRepository.flush();
                    if (!removed) {
                        jobPostingRepository.decrementSavedCount(jobId);
                    }
                    removed = true;
                }
            } catch (Exception ex) {
                log.debug("Could not sync jobStar on unsave: {}", ex.getMessage());
            }
        }

        return removed;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobSearchResultDto> getSavedJobs(Long userId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(50, Math.max(1, size > 0 ? size : 20));
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<UserSavedJob> savedPage = userSavedJobRepository.findByUserId(userId, pageable);
        List<Long> jobIds = savedPage.getContent().stream().map(UserSavedJob::getJobId).collect(Collectors.toList());

        Map<Long, JobPosting> jobMap = jobPostingRepository.findAllById(jobIds).stream()
                .collect(Collectors.toMap(JobPosting::getId, j -> j));

        Set<Long> companyIds = jobMap.values().stream()
                .map(JobPosting::getCompanyId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, com.hyrrapp.modules.superadmin.entity.Company> companyMap = new HashMap<>();
        if (!companyIds.isEmpty() && companyRepository != null) {
            try {
                companyRepository.findAllById(companyIds).forEach(c -> {
                    if (c != null && c.getId() != null) companyMap.put(c.getId(), c);
                });
            } catch (Exception ignored) {}
        }

        Map<Long, com.hyrrapp.modules.company.entity.CompanyVerification> verificationMap = new HashMap<>();
        if (!companyIds.isEmpty() && companyVerificationRepository != null) {
            try {
                companyVerificationRepository.findByCompanyIdIn(companyIds).forEach(v -> {
                    if (v != null && v.getCompany() != null && v.getCompany().getId() != null) {
                        verificationMap.put(v.getCompany().getId(), v);
                    }
                });
            } catch (Exception ignored) {}
        }

        Set<Long> appliedJobIds = new HashSet<>();
        if (userId != null && jobApplicationRepository != null) {
            try {
                List<Long> appIds = jobApplicationRepository.findAppliedJobIdsByUserId(userId);
                if (appIds != null) appliedJobIds.addAll(appIds);
            } catch (Exception e) {
                log.debug("Could not pre-fetch applied job IDs for saved jobs user {}: {}", userId, e.getMessage());
            }
        }

        List<JobSearchResultDto> dtos = new ArrayList<>();
        for (UserSavedJob s : savedPage.getContent()) {
            JobPosting j = jobMap.get(s.getJobId());
            if (j != null) {
                com.hyrrapp.modules.superadmin.entity.Company c = (j.getCompanyId() != null) ? companyMap.get(j.getCompanyId()) : null;
                com.hyrrapp.modules.company.entity.CompanyVerification v = (j.getCompanyId() != null) ? verificationMap.get(j.getCompanyId()) : null;
                boolean hasApplied = appliedJobIds.contains(j.getId());
                dtos.add(mapToDto(j, 100, true, hasApplied, null, c, v));
            }
        }

        Page<JobSearchResultDto> dtoPage = new PageImpl<>(dtos, pageable, savedPage.getTotalElements());
        return PageResponse.of(dtoPage);
    }

    @Override
    @CacheEvict(value = "job_search_filters", allEntries = true)
    public void evictSearchCache() {
        inMemoryFilterCache.clear();
        log.info("Job search cache invalidated.");
    }

    // --- Private Helper Methods ---

    private int computeRelevanceScore(JobPosting j, String[] tokens) {
        if (tokens.length == 0) return 100;

        int score = 0;
        String title = (j.getTitle() != null) ? j.getTitle().toLowerCase() : "";
        String skills = (j.getSkills() != null) ? j.getSkills().toLowerCase() : "";
        String company = (j.getCompany() != null) ? j.getCompany().toLowerCase() : "";
        String location = (j.getLocation() != null) ? j.getLocation().toLowerCase() : "";
        String desc = (j.getDescription() != null) ? j.getDescription().toLowerCase() : "";

        for (String t : tokens) {
            if (t.isBlank()) continue;
            if (title.contains(t)) score += 10;
            if (skills.contains(t)) score += 5;
            if (company.contains(t)) score += 4;
            if (location.contains(t)) score += 3;
            if (desc.contains(t)) score += 2;
        }

        // Recency boost
        if (j.getCreatedAt() != null) {
            long daysOld = Duration.between(j.getCreatedAt(), LocalDateTime.now()).toDays();
            if (daysOld <= 7) score += 2;
            else if (daysOld <= 30) score += 1;
        }

        return score;
    }

    private JobSearchResultDto mapToDto(JobPosting j, int score, boolean isSaved, boolean hasApplied) {
        return mapToDto(j, score, isSaved, hasApplied, null, null, null);
    }

    private JobSearchResultDto mapToDto(JobPosting j, int score, boolean isSaved, boolean hasApplied, com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto matchDto) {
        return mapToDto(j, score, isSaved, hasApplied, matchDto, null, null);
    }

    private JobSearchResultDto mapToDto(JobPosting j, int score, boolean isSaved, boolean hasApplied, com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto matchDto, com.hyrrapp.modules.superadmin.entity.Company company, com.hyrrapp.modules.company.entity.CompanyVerification verification) {
        String wp = extractWorkplaceType(j);
        String exp = extractExperienceLevel(j.getExperienceLevel(), j.getTitle());
        JobFreshnessPresentation freshness = resolveFreshness(j, LocalDateTime.now());
        String postedTime = freshness.getLabel();
        String companyClass = computeCompanyClass(j.getCompany());
        String logoText = (j.getCompany() != null && !j.getCompany().isBlank())
                ? j.getCompany().substring(0, 1).toUpperCase() : "H";

        List<String> skillsList = new ArrayList<>();
        if (j.getSkills() != null && !j.getSkills().isBlank()) {
            skillsList = Arrays.stream(j.getSkills().split("[,;|/]"))
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .collect(Collectors.toList());
        }

        List<String> responsibilitiesList = new ArrayList<>();
        if (j.getResponsibilities() != null && !j.getResponsibilities().isBlank()) {
            responsibilitiesList = Arrays.stream(j.getResponsibilities().split("\n"))
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .collect(Collectors.toList());
        }

        List<JobBadgeDto> badges = new ArrayList<>();
        boolean hasPromotion = j.hasActivePromotion();
        if (hasPromotion) {
            String badgeText = "URGENT_HIRING".equalsIgnoreCase(j.getPromotionTier()) ? "Urgent Hiring" : "Featured";
            badges.add(new JobBadgeDto("featured", badgeText));
        }
        badges.add(new JobBadgeDto("easy-apply", "Easy Apply"));
        if (j.getApplicationsCount() != null && j.getApplicationsCount() < 10) {
            badges.add(new JobBadgeDto("early-applicant", "Early Applicant"));
        }
        badges.add(new JobBadgeDto("meta", postedTime));

        // Module 28 — Candidate-Job Match Indicators Integration
        Double matchScore = null;
        Boolean isMatchScoreAvailable = false;
        List<String> matchedSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();
        String matchSummaryExplanation = null;

        if (matchDto != null && matchDto.isScoreAvailable() && matchDto.getMatchScore() != null) {
            matchScore = matchDto.getMatchScore();
            isMatchScoreAvailable = true;
            if (matchDto.getMatchedRequiredSkills() != null) {
                matchedSkills.addAll(matchDto.getMatchedRequiredSkills());
            }
            if (matchDto.getMissingRequiredSkills() != null) {
                missingSkills.addAll(matchDto.getMissingRequiredSkills());
            }
            matchSummaryExplanation = matchDto.getSummaryExplanation();
            badges.add(new JobBadgeDto("match-score", Math.round(matchScore) + "% Match"));
        }

        // Module 27 — Employer Identity & Verification Badge Implementation
        String companyLogoUrl = null;
        String companyProfileUrl = null;
        boolean isCompanyVerified = false;
        String employerVerificationStatus = "UNVERIFIED";
        String trustBadgeLabel = null;

        if (company != null) {
            if (company.getId() != null) {
                companyProfileUrl = "/app/user/view-company/view-company.html?companyId=" + company.getId();
            }
            if (company.getLogoUrl() != null && !company.getLogoUrl().isBlank()) {
                companyLogoUrl = company.getLogoUrl().trim();
            }

            boolean isSuspended = (company.getDeleted() != null && company.getDeleted())
                    || "SUSPENDED".equalsIgnoreCase(company.getStatus())
                    || "DELETED".equalsIgnoreCase(company.getStatus())
                    || "SUSPENDED".equalsIgnoreCase(company.getVerificationStatus())
                    || (verification != null && verification.getStatus() == com.hyrrapp.modules.company.entity.VerificationStatus.SUSPENDED);

            boolean isRejected = !isSuspended && (
                    "REJECTED".equalsIgnoreCase(company.getVerificationStatus())
                    || (verification != null && verification.getStatus() == com.hyrrapp.modules.company.entity.VerificationStatus.REJECTED)
            );

            boolean isApproved = !isSuspended && !isRejected && (
                    "APPROVED".equalsIgnoreCase(company.getVerificationStatus())
                    || "VERIFIED".equalsIgnoreCase(company.getVerificationStatus())
                    || "VERIFIED".equalsIgnoreCase(company.getVerification())
                    || (verification != null && verification.getStatus() == com.hyrrapp.modules.company.entity.VerificationStatus.APPROVED)
            );

            boolean isPending = !isSuspended && !isRejected && !isApproved && (
                    "SUBMITTED".equalsIgnoreCase(company.getVerificationStatus())
                    || "EMAIL_PENDING".equalsIgnoreCase(company.getVerificationStatus())
                    || "VERIFICATION_PENDING".equalsIgnoreCase(company.getVerificationStatus())
                    || "UNDER_REVIEW".equalsIgnoreCase(company.getVerificationStatus())
                    || "ADDITIONAL_INFO_REQUIRED".equalsIgnoreCase(company.getVerificationStatus())
                    || (verification != null && (
                           verification.getStatus() == com.hyrrapp.modules.company.entity.VerificationStatus.SUBMITTED
                        || verification.getStatus() == com.hyrrapp.modules.company.entity.VerificationStatus.EMAIL_PENDING
                        || verification.getStatus() == com.hyrrapp.modules.company.entity.VerificationStatus.VERIFICATION_PENDING
                        || verification.getStatus() == com.hyrrapp.modules.company.entity.VerificationStatus.UNDER_REVIEW
                        || verification.getStatus() == com.hyrrapp.modules.company.entity.VerificationStatus.ADDITIONAL_INFO_REQUIRED
                       ))
            );

            if (isSuspended) {
                employerVerificationStatus = "SUSPENDED";
                isCompanyVerified = false;
                trustBadgeLabel = null;
            } else if (isRejected) {
                employerVerificationStatus = "REJECTED";
                isCompanyVerified = false;
                trustBadgeLabel = null;
            } else if (isApproved) {
                employerVerificationStatus = "VERIFIED";
                isCompanyVerified = true;
                trustBadgeLabel = "Verified Employer";
            } else if (isPending) {
                employerVerificationStatus = "PENDING";
                isCompanyVerified = false;
                trustBadgeLabel = null;
            } else {
                employerVerificationStatus = "UNVERIFIED";
                isCompanyVerified = false;
                trustBadgeLabel = null;
            }
        } else if (j.getCompanyId() != null) {
            companyProfileUrl = "/app/user/view-company/view-company.html?companyId=" + j.getCompanyId();
        }

        if (isCompanyVerified) {
            badges.add(new JobBadgeDto("verified", "Verified Employer"));
        }

        // Module 16 & 28 — Salary Disclosure, Compensation Range, Currency & Negotiability Standardization
        com.hyrrapp.modules.jobs.compensation.JobCompensationDto compensationDto = null;
        if (jobCompensationService != null) {
            try {
                compensationDto = jobCompensationService.resolveCompensation(j, false);
            } catch (Exception ex) {
                log.debug("Failed to resolve compensation in search for job id={}: {}", j.getId(), ex.getMessage());
            }
        }

        boolean hasSalaryData = (compensationDto != null && compensationDto.getDisclosureStatus() == com.hyrrapp.modules.jobs.compensation.SalaryDisclosureStatus.DISCLOSED)
                || j.getSalaryMin() != null
                || j.getSalaryMax() != null
                || (j.getSalaryRange() != null && !j.getSalaryRange().isBlank() && !j.getSalaryRange().equalsIgnoreCase("Not Disclosed"));
        boolean isDisclosed = !Boolean.FALSE.equals(j.getIsSalaryDisclosed()) && hasSalaryData;
        String salaryDisplay;
        if (compensationDto != null && compensationDto.getDisplayLabel() != null) {
            salaryDisplay = compensationDto.getDisplayLabel();
            if (isDisclosed && Boolean.TRUE.equals(j.getIsSalaryNegotiable()) && !salaryDisplay.contains("Negotiable")) {
                salaryDisplay += " (Negotiable)";
            }
        } else if (!isDisclosed) {
            salaryDisplay = Boolean.TRUE.equals(j.getIsSalaryNegotiable()) ? "Salary negotiable" : "Salary not disclosed";
        } else if (j.getFormattedSalary(false) != null) {
            salaryDisplay = j.getFormattedSalary(false);
            if (Boolean.TRUE.equals(j.getIsSalaryNegotiable()) && !salaryDisplay.contains("Negotiable")) {
                salaryDisplay += " (Negotiable)";
            }
        } else {
            salaryDisplay = Boolean.TRUE.equals(j.getIsSalaryNegotiable()) ? "Salary negotiable" : "Salary not disclosed";
        }
        Integer salaryMin = (isDisclosed && j.getSalaryMin() != null) ? j.getSalaryMin().intValue() : null;
        Integer salaryMax = (isDisclosed && j.getSalaryMax() != null) ? j.getSalaryMax().intValue() : null;

        // Module 14 — Job Freshness, Data Completeness & Stale Information Detection
        com.hyrrapp.modules.jobs.quality.JobInformationQualityDto qualityDto = null;
        if (jobQualityEvaluationService != null) {
            try {
                qualityDto = jobQualityEvaluationService.evaluateQuality(j);
            } catch (Exception ex) {
                log.debug("Failed to evaluate job quality in search for job id={}: {}", j.getId(), ex.getMessage());
            }
        }

        // Module 15 — Trust Signal Consistency, Provenance & End-to-End Verification
        com.hyrrapp.modules.jobs.trust.JobTrustAssessmentDto trustAssessmentDto = null;
        if (trustConsistencyValidationService != null) {
            try {
                trustAssessmentDto = trustConsistencyValidationService.evaluateTrustConsistency(j);
            } catch (Exception ex) {
                log.debug("Failed to evaluate trust consistency in search for job id={}: {}", j.getId(), ex.getMessage());
            }
        }

        // Module 17 — Employment Type, Work Mode, Workplace Location & Working Conditions Integration
        com.hyrrapp.modules.jobs.workplace.JobWorkplaceArrangementDto workplaceDto = null;
        if (jobWorkplaceService != null) {
            try {
                workplaceDto = jobWorkplaceService.resolveWorkplaceArrangement(j);
            } catch (Exception ex) {
                log.debug("Failed to resolve workplace arrangement in search for job id={}: {}", j.getId(), ex.getMessage());
            }
        }

        // Module 18 — Benefits, Experience Requirements, Qualifications & Job Requirement Completeness
        com.hyrrapp.modules.jobs.requirements.JobRequirementsDto requirementsDto = null;
        if (jobRequirementsService != null) {
            try {
                requirementsDto = jobRequirementsService.resolveRequirements(j);
            } catch (Exception ex) {
                log.debug("Failed to resolve requirements in search for job id={}: {}", j.getId(), ex.getMessage());
            }
        }

        // Module 19 — Missing, Unavailable, Unverified & Conflicting Job Information Handling
        com.hyrrapp.modules.jobs.information.JobInformationHandlingDto infoDto = null;
        if (jobInformationHandlingService != null) {
            try {
                infoDto = jobInformationHandlingService.evaluateInformationHandling(j, false);
            } catch (Exception ex) {
                log.debug("Failed to resolve information handling in search for job id={}: {}", j.getId(), ex.getMessage());
            }
        }

        // Module 37 — Recruiter Response Commitments & Pre-Application Responsiveness Signals
        com.hyrrapp.modules.jobs.responsiveness.dto.JobResponsivenessSignalDto responsivenessSignalDto = null;
        if (jobResponsivenessSignalService != null) {
            try {
                responsivenessSignalDto = jobResponsivenessSignalService.resolveJobSignal(j.getId());
            } catch (Exception ex) {
                log.debug("Failed to resolve responsiveness signal in search for job id={}: {}", j.getId(), ex.getMessage());
            }
        }

        return JobSearchResultDto.builder()
                .id(j.getId())
                .companyId(j.getCompanyId())
                .title(j.getTitle() != null ? j.getTitle() : "Untitled Role")
                .subtitle(j.getSubtitle())
                .company(j.getCompany() != null ? j.getCompany() : "Enterprise Company")
                .companyDomain(j.getCompanyDomain())
                .companyLogoUrl(companyLogoUrl)
                .isCompanyVerified(isCompanyVerified)
                .employerVerificationStatus(employerVerificationStatus)
                .companyProfileUrl(companyProfileUrl)
                .trustBadgeLabel(trustBadgeLabel)
                .location(j.getLocation() != null ? j.getLocation() : "Remote / On-site")
                .locationId(j.getLocationId())
                .categoryId(j.getCategoryId())
                .employmentType(j.getEmploymentType() != null ? j.getEmploymentType() : "Full-time")
                .department(j.getDepartment() != null ? j.getDepartment() : "Engineering")
                .experienceLevel(exp)
                .workplaceType(wp)
                .salary(salaryDisplay)
                .salaryMin(salaryMin)
                .salaryMax(salaryMax)
                .currency(j.getCurrency() != null ? j.getCurrency() : "INR")
                .payPeriod(j.getPayPeriod() != null ? j.getPayPeriod() : "ANNUAL")
                .compensationType(j.getCompensationType() != null ? j.getCompensationType() : "RANGE")
                .isSalaryNegotiable(Boolean.TRUE.equals(j.getIsSalaryNegotiable()))
                .isSalaryDisclosed(isDisclosed)
                .description(j.getDescription())
                .responsibilities(responsibilitiesList)
                .skills(j.getSkills())
                .skillsList(skillsList)
                .requiredSkills(j.getRequiredSkills())
                .preferredSkills(j.getPreferredSkills())
                .requiredQualifications(j.getRequiredQualifications())
                .preferredQualifications(j.getPreferredQualifications())
                .minExperienceYears(j.getMinExperienceYears())
                .maxExperienceYears(j.getMaxExperienceYears())
                .experienceRangeFormatted(j.getFormattedExperienceRange())
                .educationRequirement(j.getEducationRequirement())
                .certificationsRequirement(j.getCertificationsRequirement())
                .hasScreeningQuestions(Boolean.TRUE.equals(j.getHasScreeningQuestions()) || j.getDynamicFormId() != null)
                .applicantsCount(j.getApplicationsCount() != null ? j.getApplicationsCount() : 0)
                .openingsCount(j.getOpeningsCount() != null ? j.getOpeningsCount() : 1)
                .requireResume(j.getRequireResume() != null ? j.getRequireResume() : true)
                .status(j.getStatus() != null ? j.getStatus() : "ACTIVE")
                .createdAt(j.getCreatedAt())
                .publishedAt(j.getPublishedAt())
                .updatedAt(j.getUpdatedAt())
                .expiresAt(j.getExpiresAt())
                .postedTime(postedTime)
                .freshnessLabel(freshness.getLabel())
                .freshnessCategory(freshness.getCategory())
                .isClosingSoon(freshness.isClosingSoon())
                .matchScore(matchScore)
                .isMatchScoreAvailable(isMatchScoreAvailable)
                .matchedSkills(matchedSkills)
                .missingSkills(missingSkills)
                .matchSummaryExplanation(matchSummaryExplanation)
                .logoText(logoText)
                .companyClass(companyClass)
                .relevanceScore(score)
                .isSaved(isSaved)
                .isStarred(isSaved)
                .starCount(j.getSavedCount() != null ? j.getSavedCount() : 0)
                .savedCount(j.getSavedCount() != null ? j.getSavedCount() : 0)
                .hasApplied(hasApplied)
                .easyApply(true)
                .earlyApplicant(j.getApplicationsCount() != null && j.getApplicationsCount() < 10)
                .isFeatured(hasPromotion)
                .promotionTier(hasPromotion ? j.getPromotionTier() : null)
                .promotionExpiresAt(hasPromotion ? j.getPromotionExpiresAt() : null)
                .badges(badges)
                .informationQuality(qualityDto)
                .trustAssessment(trustAssessmentDto)
                .compensation(compensationDto)
                .workplaceArrangement(workplaceDto)
                .requirementsSummary(requirementsDto)
                .informationHandling(infoDto)
                .matchResult(matchDto)
                .responsivenessSignal(responsivenessSignalDto)
                .build();
    }

    private String extractWorkplaceType(JobPosting j) {
        if (j == null) return "On-site";
        if (j.getWorkMode() != null && !j.getWorkMode().isBlank()) {
            String wm = j.getWorkMode().trim().toLowerCase();
            if (wm.contains("remote")) return "Remote";
            if (wm.contains("hybrid")) return "Hybrid";
            if (wm.contains("on-site") || wm.contains("onsite")) return "On-site";
            return j.getWorkMode();
        }
        return extractWorkplaceType(j.getLocation(), j.getTitle());
    }

    private String extractWorkplaceType(String location, String title) {
        String combined = ((location != null ? location : "") + " " + (title != null ? title : "")).toLowerCase();
        if (combined.contains("remote")) return "Remote";
        if (combined.contains("hybrid")) return "Hybrid";
        return "On-site";
    }

    private String extractExperienceLevel(String level, String title) {
        if (level != null && !level.isBlank()) {
            String l = level.toLowerCase();
            if (l.contains("entry") || l.contains("junior")) return "Entry-level";
            if (l.contains("lead") || l.contains("staff") || l.contains("architect")) return "Lead / Staff";
            if (l.contains("director") || l.contains("executive") || l.contains("head") || l.contains("vp")) return "Director / Executive";
            if (l.contains("mid") || l.contains("senior")) return "Mid-Senior level";
            return level;
        }

        if (title != null) {
            String t = title.toLowerCase();
            if (t.contains("intern") || t.contains("junior") || t.contains("associate") || t.contains("entry")) return "Entry-level";
            if (t.contains("lead") || t.contains("staff") || t.contains("principal") || t.contains("architect")) return "Lead / Staff";
            if (t.contains("director") || t.contains("head") || t.contains("vp")) return "Director / Executive";
        }
        return "Mid-Senior level";
    }

    public static class JobFreshnessPresentation {
        private final String label;
        private final String category; // RECENT, NORMAL, UPDATED, CLOSING_SOON, CLOSED
        private final boolean closingSoon;

        public JobFreshnessPresentation(String label, String category, boolean closingSoon) {
            this.label = label;
            this.category = category;
            this.closingSoon = closingSoon;
        }

        public String getLabel() { return label; }
        public String getCategory() { return category; }
        public boolean isClosingSoon() { return closingSoon; }
    }

    public JobFreshnessPresentation resolveFreshness(JobPosting j, LocalDateTime now) {
        if (j == null) {
            return new JobFreshnessPresentation("Recently posted", "NORMAL", false);
        }
        if (now == null) {
            now = LocalDateTime.now();
        }

        String lifecycle = j.getStatus() != null ? j.getStatus().toUpperCase() : "ACTIVE";

        // 1. Lifecycle check: Closed or Expired
        if ("CLOSED".equals(lifecycle) || j.getClosedAt() != null) {
            return new JobFreshnessPresentation("Applications closed", "CLOSED", false);
        }
        if (j.getExpiresAt() != null && j.getExpiresAt().isBefore(now)) {
            return new JobFreshnessPresentation("Expired", "CLOSED", false);
        }

        // 2. Closing soon check: Active listing expiring within 72 hours
        if (j.getExpiresAt() != null && !j.getExpiresAt().isBefore(now)) {
            long hoursToClose = Duration.between(now, j.getExpiresAt()).toHours();
            if (hoursToClose <= 72) {
                String closingLabel;
                if (hoursToClose <= 24) {
                    long h = Math.max(1, hoursToClose);
                    closingLabel = "Closing in " + h + (h == 1 ? " hour" : " hours");
                } else {
                    long d = Math.max(1, Duration.between(now, j.getExpiresAt()).toDays());
                    closingLabel = "Closing in " + d + (d == 1 ? " day" : " days");
                }
                return new JobFreshnessPresentation(closingLabel, "CLOSING_SOON", true);
            }
        }

        // 3. Authoritative publication timestamp vs Creation timestamp
        LocalDateTime pubDate = j.getPublishedAt();
        if (pubDate == null) {
            pubDate = j.getApprovedAt();
        }
        if (pubDate == null) {
            pubDate = j.getCreatedAt();
        }

        if (pubDate == null) {
            return new JobFreshnessPresentation("Recently posted", "NORMAL", false);
        }

        // Future timestamp protection (minor clock skew or scheduled posting)
        if (pubDate.isAfter(now)) {
            return new JobFreshnessPresentation("Just now", "RECENT", false);
        }

        Duration pubDuration = Duration.between(pubDate, now);
        long pubDays = pubDuration.toDays();
        long pubHours = pubDuration.toHours();

        // 4. Update vs Publication check:
        // A job edited after publication should not falsely claim to be newly published.
        if (j.getUpdatedAt() != null && j.getUpdatedAt().isAfter(pubDate)) {
            Duration timeSincePub = Duration.between(pubDate, j.getUpdatedAt());
            // If modified at least 24 hours after publication:
            if (timeSincePub.toHours() >= 24) {
                Duration updateDuration = Duration.between(j.getUpdatedAt(), now);
                if (!updateDuration.isNegative()) {
                    long updDays = updateDuration.toDays();
                    long updHours = updateDuration.toHours();
                    if (updHours < 24) {
                        return new JobFreshnessPresentation("Updated today", "UPDATED", false);
                    } else if (updDays <= 7) {
                        return new JobFreshnessPresentation("Updated " + updDays + (updDays == 1 ? " day ago" : " days ago"), "UPDATED", false);
                    }
                }
            }
        }

        // 5. Standard publication freshness
        if (pubHours < 1) {
            return new JobFreshnessPresentation("Just now", "RECENT", false);
        }
        if (pubHours < 24) {
            return new JobFreshnessPresentation("Posted " + pubHours + (pubHours == 1 ? " hour ago" : " hours ago"), "RECENT", false);
        }
        if (pubDays == 1) {
            return new JobFreshnessPresentation("Posted 1 day ago", "RECENT", false);
        }
        if (pubDays <= 7) {
            return new JobFreshnessPresentation("Posted " + pubDays + " days ago", "RECENT", false);
        }
        if (pubDays <= 30) {
            return new JobFreshnessPresentation("Posted " + pubDays + " days ago", "NORMAL", false);
        }
        return new JobFreshnessPresentation("Posted 30+ days ago", "NORMAL", false);
    }

    private String computeCompanyClass(String company) {
        if (company == null) return "default";
        String low = company.toLowerCase();
        if (low.contains("google")) return "google";
        if (low.contains("uber")) return "uber";
        if (low.contains("swiggy")) return "swiggy";
        if (low.contains("razorpay")) return "razorpay";
        if (low.contains("phonepe")) return "phonepe";
        if (low.contains("stripe")) return "stripe";
        if (low.contains("microsoft")) return "microsoft";
        if (low.contains("hcl")) return "hcltech";
        if (low.contains("tcs") || low.contains("tata")) return "tcs";
        return "default";
    }

    private String highlightMatch(String text, String term) {
        int idx = text.toLowerCase().indexOf(term.toLowerCase());
        if (idx < 0) return text;
        return text.substring(0, idx) + "<b>" + text.substring(idx, idx + term.length()) + "</b>" + text.substring(idx + term.length());
    }

}
