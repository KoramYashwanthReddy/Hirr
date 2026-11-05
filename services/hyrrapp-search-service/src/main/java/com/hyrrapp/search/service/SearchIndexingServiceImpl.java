package com.hyrrapp.search.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.dto.ReindexResponse;
import com.hyrrapp.search.engine.SearchEngine;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.SearchInboxEvent;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.SearchInboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
public class SearchIndexingServiceImpl implements SearchIndexingService {

    private final SearchEngine searchEngine;
    private final JobSearchProjectionRepository jobRepository;
    private final CompanySearchProjectionRepository companyRepository;
    private final CandidateSearchProjectionRepository candidateRepository;
    private final SearchInboxEventRepository inboxEventRepository;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<com.hyrrapp.search.privacy.SearchDataDeletionService> deletionServiceProvider;

    public SearchIndexingServiceImpl(
            SearchEngine searchEngine,
            JobSearchProjectionRepository jobRepository,
            CompanySearchProjectionRepository companyRepository,
            CandidateSearchProjectionRepository candidateRepository,
            SearchInboxEventRepository inboxEventRepository,
            ObjectMapper objectMapper) {
        this(searchEngine, jobRepository, companyRepository, candidateRepository, inboxEventRepository, objectMapper, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public SearchIndexingServiceImpl(
            SearchEngine searchEngine,
            JobSearchProjectionRepository jobRepository,
            CompanySearchProjectionRepository companyRepository,
            CandidateSearchProjectionRepository candidateRepository,
            SearchInboxEventRepository inboxEventRepository,
            ObjectMapper objectMapper,
            ObjectProvider<com.hyrrapp.search.privacy.SearchDataDeletionService> deletionServiceProvider) {
        this.searchEngine = searchEngine;
        this.jobRepository = jobRepository;
        this.companyRepository = companyRepository;
        this.candidateRepository = candidateRepository;
        this.inboxEventRepository = inboxEventRepository;
        this.objectMapper = objectMapper;
        this.deletionServiceProvider = deletionServiceProvider;
    }

    @Override
    @Transactional
    public void indexJob(JobSearchProjection job) {
        searchEngine.indexJob(job);
    }

    @Override
    @Transactional
    public void deleteJob(Long jobId) {
        searchEngine.deleteJob(jobId);
        if (deletionServiceProvider != null) {
            com.hyrrapp.search.privacy.SearchDataDeletionService ds = deletionServiceProvider.getIfAvailable();
            if (ds != null) {
                ds.deleteEntity(com.hyrrapp.search.document.SearchEntityType.JOB, jobId, null, 0L, "INTERNAL_DELETE_JOB");
            }
        }
    }

    @Override
    @Transactional
    public void indexCompany(CompanySearchProjection company) {
        searchEngine.indexCompany(company);
    }

    @Override
    @Transactional
    public void deleteCompany(Long companyId) {
        searchEngine.deleteCompany(companyId);
        if (deletionServiceProvider != null) {
            com.hyrrapp.search.privacy.SearchDataDeletionService ds = deletionServiceProvider.getIfAvailable();
            if (ds != null) {
                ds.deleteEntity(com.hyrrapp.search.document.SearchEntityType.COMPANY, companyId, companyId, 0L, "INTERNAL_DELETE_COMPANY");
            }
        }
    }

    @Override
    @Transactional
    public void indexCandidate(CandidateSearchProjection candidate) {
        searchEngine.indexCandidate(candidate);
    }

    @Override
    @Transactional
    public void deleteCandidate(Long candidateId) {
        searchEngine.deleteCandidate(candidateId);
        if (deletionServiceProvider != null) {
            com.hyrrapp.search.privacy.SearchDataDeletionService ds = deletionServiceProvider.getIfAvailable();
            if (ds != null) {
                ds.deleteEntity(com.hyrrapp.search.document.SearchEntityType.CANDIDATE, candidateId, null, 0L, "INTERNAL_DELETE_CANDIDATE");
            }
        }
    }

    @Override
    @Transactional
    public ReindexResponse reindexAll(String entityType) {
        long start = System.currentTimeMillis();
        String type = (entityType != null && !entityType.isBlank()) ? entityType.toUpperCase() : "ALL";
        long count = 0;

        if ("ALL".equals(type) || "JOBS".equals(type)) {
            for (JobSearchProjection job : jobRepository.findAll()) {
                searchEngine.indexJob(job);
                count++;
            }
        }

        if ("ALL".equals(type) || "COMPANIES".equals(type)) {
            for (CompanySearchProjection company : companyRepository.findAll()) {
                searchEngine.indexCompany(company);
                count++;
            }
        }

        if ("ALL".equals(type) || "CANDIDATES".equals(type)) {
            for (CandidateSearchProjection candidate : candidateRepository.findAll()) {
                searchEngine.indexCandidate(candidate);
                count++;
            }
        }

        long duration = System.currentTimeMillis() - start;
        return ReindexResponse.builder()
                .entityType(type)
                .totalIndexed(count)
                .executionTimeMs(duration)
                .status("COMPLETED")
                .build();
    }

    @Override
    @Transactional
    public boolean processInboxEvent(String eventId, String eventType, String aggregateId, String payload) {
        if (inboxEventRepository.existsById(eventId)) {
            log.info("Duplicate event {} ignored (idempotent)", eventId);
            return false;
        }

        try {
            switch (eventType) {
                case "JobPostingPublishedEvent", "JobPostingUpdatedEvent" -> {
                    JsonNode node = objectMapper.readTree(payload);
                    Long id = Long.parseLong(aggregateId);
                    JobSearchProjection job = JobSearchProjection.builder()
                            .id(id)
                            .title(node.path("title").asText("Job Posting " + id))
                            .companyName(node.path("companyName").asText("Company"))
                            .companyId(node.has("companyId") ? node.path("companyId").asLong() : null)
                            .location(node.path("location").asText(null))
                            .workMode(node.path("workMode").asText("HYBRID"))
                            .employmentType(node.path("employmentType").asText("FULL_TIME"))
                            .experienceLevel(node.path("experienceLevel").asText("MID_LEVEL"))
                            .department(node.path("department").asText(null))
                            .skills(node.path("skills").asText(""))
                            .salaryMin(node.has("salaryMin") ? node.path("salaryMin").asInt() : null)
                            .salaryMax(node.has("salaryMax") ? node.path("salaryMax").asInt() : null)
                            .currency(node.path("currency").asText("INR"))
                            .description(node.path("description").asText(""))
                            .status("ACTIVE")
                            .postedAt(LocalDateTime.now())
                            .updatedAt(LocalDateTime.now())
                            .easyApply(node.path("easyApply").asBoolean(false))
                            .applicantCount(node.path("applicantCount").asInt(0))
                            .build();
                    indexJob(job);
                }
                case "JobPostingClosedEvent", "JobPostingDeletedEvent" -> {
                    deleteJob(Long.parseLong(aggregateId));
                }
                case "CompanyCreatedEvent", "CompanyUpdatedEvent" -> {
                    JsonNode node = objectMapper.readTree(payload);
                    Long id = Long.parseLong(aggregateId);
                    CompanySearchProjection company = CompanySearchProjection.builder()
                            .id(id)
                            .name(node.path("name").asText("Company " + id))
                            .industry(node.path("industry").asText(null))
                            .location(node.path("location").asText(null))
                            .description(node.path("description").asText(null))
                            .website(node.path("website").asText(null))
                            .sizeRange(node.path("sizeRange").asText(null))
                            .logoUrl(node.path("logoUrl").asText(null))
                            .activeJobsCount(node.path("activeJobsCount").asInt(0))
                            .verified(node.path("verified").asBoolean(true))
                            .status(node.path("status").asText("ACTIVE"))
                            .updatedAt(LocalDateTime.now())
                            .build();
                    indexCompany(company);
                }
                case "ProfileUpdatedEvent" -> {
                    JsonNode node = objectMapper.readTree(payload);
                    Long userId = Long.parseLong(aggregateId);
                    CandidateSearchProjection candidate = CandidateSearchProjection.builder()
                            .id(userId)
                            .userId(userId)
                            .fullName(node.path("fullName").asText("Candidate " + userId))
                            .headline(node.path("headline").asText(null))
                            .location(node.path("location").asText(null))
                            .skills(node.path("skills").asText(""))
                            .experienceYears(node.path("experienceYears").asInt(0))
                            .currentCompany(node.path("currentCompany").asText(null))
                            .avatarUrl(node.path("avatarUrl").asText(null))
                            .publicProfile(node.path("publicProfile").asBoolean(true))
                            .searchable(node.path("searchable").asBoolean(true))
                            .updatedAt(LocalDateTime.now())
                            .build();
                    indexCandidate(candidate);
                }
                case "UserDeletedEvent", "AccountDeletedEvent" -> {
                    Long userId = Long.parseLong(aggregateId);
                    if (deletionServiceProvider != null) {
                        com.hyrrapp.search.privacy.SearchDataDeletionService ds = deletionServiceProvider.getIfAvailable();
                        if (ds != null) {
                            ds.purgeUserData(userId, "INBOX_USER_DELETED");
                        }
                    }
                }
                default -> log.warn("Unhandled search inbox event type: {}", eventType);
            }

            String safePayload = com.hyrrapp.search.privacy.SearchPrivacySanitizer.maskSensitiveText(payload);
            SearchInboxEvent record = SearchInboxEvent.builder()
                    .id(eventId)
                    .eventType(eventType)
                    .aggregateId(aggregateId)
                    .payload(safePayload != null && safePayload.length() > 2000 ? safePayload.substring(0, 2000) : safePayload)
                    .processedAt(LocalDateTime.now())
                    .status("PROCESSED")
                    .build();
            inboxEventRepository.save(record);
            return true;

        } catch (Exception ex) {
            log.error("Failed processing search inbox event {}: {}", eventId, ex.getMessage(), ex);
            SearchInboxEvent record = SearchInboxEvent.builder()
                    .id(eventId)
                    .eventType(eventType)
                    .aggregateId(aggregateId)
                    .payload(payload)
                    .processedAt(LocalDateTime.now())
                    .status("FAILED: " + ex.getMessage())
                    .build();
            inboxEventRepository.save(record);
            return false;
        }
    }
}
