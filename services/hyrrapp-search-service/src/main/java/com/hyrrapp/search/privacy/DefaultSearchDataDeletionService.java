package com.hyrrapp.search.privacy;

import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchDocumentId;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.RecruitmentDocumentSearchProjection;
import com.hyrrapp.search.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Enterprise implementation of {@link SearchDataDeletionService} for HUSP (Module 44).
 * Enforces authoritative deletion propagation, anti-resurrection tombstones,
 * and comprehensive user/tenant privacy erasure.
 */
@Slf4j
@Service
public class DefaultSearchDataDeletionService implements SearchDataDeletionService {

    private final SearchTombstoneRepository tombstoneRepository;
    private final ObjectProvider<OpenSearchClient> clientProvider;
    private final OpenSearchProperties openSearchProperties;
    private final CanonicalIndexRegistry indexRegistry;
    private final JobSearchProjectionRepository jobRepository;
    private final CandidateSearchProjectionRepository candidateRepository;
    private final CompanySearchProjectionRepository companyRepository;
    private final RecruitmentDocumentSearchProjectionRepository documentRepository;
    private final RecentSearchHistoryRepository recentSearchHistoryRepository;
    private final PopularSearchQueryRepository popularSearchQueryRepository;
    private final ObjectProvider<SearchCacheService> cacheServiceProvider;
    private final SearchPrivacyProperties privacyProperties;
    private final ObjectProvider<com.hyrrapp.search.observability.SearchOperationMetrics> metricsProvider;

    public DefaultSearchDataDeletionService(
            SearchTombstoneRepository tombstoneRepository,
            ObjectProvider<OpenSearchClient> clientProvider,
            OpenSearchProperties openSearchProperties,
            CanonicalIndexRegistry indexRegistry,
            JobSearchProjectionRepository jobRepository,
            CandidateSearchProjectionRepository candidateRepository,
            CompanySearchProjectionRepository companyRepository,
            RecruitmentDocumentSearchProjectionRepository documentRepository,
            RecentSearchHistoryRepository recentSearchHistoryRepository,
            PopularSearchQueryRepository popularSearchQueryRepository,
            ObjectProvider<SearchCacheService> cacheServiceProvider,
            SearchPrivacyProperties privacyProperties) {
        this(tombstoneRepository, clientProvider, openSearchProperties, indexRegistry,
                jobRepository, candidateRepository, companyRepository, documentRepository,
                recentSearchHistoryRepository, popularSearchQueryRepository, cacheServiceProvider,
                privacyProperties, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public DefaultSearchDataDeletionService(
            SearchTombstoneRepository tombstoneRepository,
            ObjectProvider<OpenSearchClient> clientProvider,
            OpenSearchProperties openSearchProperties,
            CanonicalIndexRegistry indexRegistry,
            JobSearchProjectionRepository jobRepository,
            CandidateSearchProjectionRepository candidateRepository,
            CompanySearchProjectionRepository companyRepository,
            RecruitmentDocumentSearchProjectionRepository documentRepository,
            RecentSearchHistoryRepository recentSearchHistoryRepository,
            PopularSearchQueryRepository popularSearchQueryRepository,
            ObjectProvider<SearchCacheService> cacheServiceProvider,
            SearchPrivacyProperties privacyProperties,
            ObjectProvider<com.hyrrapp.search.observability.SearchOperationMetrics> metricsProvider) {
        this.tombstoneRepository = tombstoneRepository;
        this.clientProvider = clientProvider;
        this.openSearchProperties = openSearchProperties;
        this.indexRegistry = indexRegistry;
        this.jobRepository = jobRepository;
        this.candidateRepository = candidateRepository;
        this.companyRepository = companyRepository;
        this.documentRepository = documentRepository;
        this.recentSearchHistoryRepository = recentSearchHistoryRepository;
        this.popularSearchQueryRepository = popularSearchQueryRepository;
        this.cacheServiceProvider = cacheServiceProvider;
        this.privacyProperties = privacyProperties;
        this.metricsProvider = metricsProvider;
    }

    private void recordDeletionMetric(String domain, String outcome, long startNanos) {
        if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
            long duration = System.nanoTime() - startNanos;
            metricsProvider.getIfAvailable().recordDeletion(domain, outcome, duration);
        }
    }

    @Override
    @Transactional
    public DeletionOutcome deleteEntity(
            SearchEntityType entityType,
            Long entityId,
            Long tenantId,
            Long version,
            String reason) {

        long startNanos = System.nanoTime();
        if (entityType == null || entityId == null) {
            throw new IllegalArgumentException("entityType and entityId must not be null");
        }

        try {
            LocalDateTime now = LocalDateTime.now();
            long effectiveVersion = version != null ? version : 0L;

            // 1. Record / update anti-resurrection tombstone
            SearchTombstone tombstone = tombstoneRepository.findByEntityTypeAndEntityId(entityType, entityId)
                    .orElseGet(() -> SearchTombstone.builder()
                            .entityType(entityType)
                            .entityId(entityId)
                            .tenantId(tenantId)
                            .build());

            tombstone.setAggregateVersion(Math.max(effectiveVersion,
                    tombstone.getAggregateVersion() != null ? tombstone.getAggregateVersion() : 0L));
            tombstone.setDeletedAt(now);
            tombstone.setExpiresAt(now.plusDays(privacyProperties.getTombstoneRetentionDays()));
            tombstone.setReason(reason != null ? reason : "AUTHORITATIVE_DELETION");
            tombstoneRepository.save(tombstone);

            // 2. Delete projection from local database
            boolean projectionDeleted = deleteProjection(entityType, entityId);

            // 3. Delete document from OpenSearch index/alias
            boolean osDeleted = deleteFromOpenSearch(entityType, entityId);

            // 4. Invalidate multi-tier search caches
            boolean cacheEvicted = invalidateCache(entityType, tenantId);

            log.info("Authoritative deletion executed for {} ID={}, tenantId={}, version={}, reason={}",
                    entityType, entityId, tenantId, effectiveVersion, reason);

            recordDeletionMetric(entityType.getCode(), "success", startNanos);

            return DeletionOutcome.builder()
                    .entityType(entityType.getCode())
                    .entityId(entityId)
                    .tenantId(tenantId)
                    .openSearchDeleted(osDeleted)
                    .projectionDeleted(projectionDeleted)
                    .tombstoneCreated(true)
                    .cacheEvicted(cacheEvicted)
                    .deletedAt(now)
                    .build();
        } catch (Exception ex) {
            recordDeletionMetric(entityType.getCode(), "failure", startNanos);
            throw ex;
        }
    }

    @Override
    @Transactional
    public UserPurgeOutcome purgeUserData(Long userId, String reason) {
        long startNanos = System.nanoTime();
        if (userId == null) {
            throw new IllegalArgumentException("userId must not be null");
        }

        try {
            String auditRef = "GDPR-PURGE-" + UUID.randomUUID().toString().substring(0, 8);
            LocalDateTime now = LocalDateTime.now();

            // 1. Delete all personal search history for this user
            recentSearchHistoryRepository.deleteByUserId(userId);

            // 2. If candidate profile exists, purge candidate projection and OpenSearch document
            boolean candidateDeleted = false;
            boolean cacheEvicted;
            Optional<CandidateSearchProjection> candidateOpt = candidateRepository.findByUserId(userId);
            if (candidateOpt.isPresent()) {
                CandidateSearchProjection candidate = candidateOpt.get();
                DeletionOutcome delOutcome = deleteEntity(SearchEntityType.CANDIDATE, candidate.getId(), null, 0L, "USER_PURGE_" + auditRef);
                candidateDeleted = true;
                cacheEvicted = delOutcome.isCacheEvicted();
            } else {
                cacheEvicted = invalidateCache(SearchEntityType.CANDIDATE, null);
            }

            log.info("User search privacy purge executed for userId={} [ref={}]: candidateDeleted={}",
                    userId, auditRef, candidateDeleted);

            recordDeletionMetric("candidate", "success", startNanos);

            return UserPurgeOutcome.builder()
                    .userId(userId)
                    .searchHistoryPurged(true)
                    .candidateProfileDeleted(candidateDeleted)
                    .cacheEvicted(cacheEvicted)
                    .auditReference(auditRef)
                    .purgedAt(now)
                    .build();
        } catch (Exception ex) {
            recordDeletionMetric("candidate", "failure", startNanos);
            throw ex;
        }
    }

    @Override
    @Transactional
    public TenantPurgeOutcome purgeTenantData(Long tenantId, String reason) {
        long startNanos = System.nanoTime();
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId must not be null");
        }

        try {
            String auditRef = "TENANT-PURGE-" + UUID.randomUUID().toString().substring(0, 8);
            LocalDateTime now = LocalDateTime.now();

            // 1. Delete all jobs belonging to tenant
            List<JobSearchProjection> jobs = jobRepository.findByCompanyId(tenantId);
            for (JobSearchProjection job : jobs) {
                deleteFromOpenSearch(SearchEntityType.JOB, job.getId());
                saveTombstone(SearchEntityType.JOB, job.getId(), tenantId, "TENANT_PURGE_" + auditRef);
            }
            jobRepository.deleteByCompanyId(tenantId);

            // 2. Delete all recruitment documents belonging to tenant
            List<RecruitmentDocumentSearchProjection> docs = documentRepository.findByCompanyId(tenantId);
            for (RecruitmentDocumentSearchProjection doc : docs) {
                deleteFromOpenSearch(SearchEntityType.DOCUMENT, doc.getId());
                saveTombstone(SearchEntityType.DOCUMENT, doc.getId(), tenantId, "TENANT_PURGE_" + auditRef);
            }
            documentRepository.deleteAll(docs);

            // 3. Delete company projection if present
            boolean companyDeleted = false;
            if (companyRepository.existsById(tenantId)) {
                deleteFromOpenSearch(SearchEntityType.COMPANY, tenantId);
                saveTombstone(SearchEntityType.COMPANY, tenantId, tenantId, "TENANT_PURGE_" + auditRef);
                companyRepository.deleteById(tenantId);
                companyDeleted = true;
            }

            // 4. Delete tenant-scoped popular query aggregations
            popularSearchQueryRepository.deleteByTenantId(tenantId);

            // 5. Invalidate tenant caches
            boolean cacheEvicted = invalidateCache(null, tenantId);

            log.info("Tenant search privacy purge executed for tenantId={} [ref={}]: deletedJobs={}, deletedDocs={}, companyDeleted={}",
                    tenantId, auditRef, jobs.size(), docs.size(), companyDeleted);

            recordDeletionMetric("all", "success", startNanos);

            return TenantPurgeOutcome.builder()
                    .tenantId(tenantId)
                    .deletedJobsCount(jobs.size())
                    .deletedDocumentsCount(docs.size())
                    .companyDeleted(companyDeleted)
                    .popularQueriesDeleted(true)
                    .cacheEvicted(cacheEvicted)
                    .auditReference(auditRef)
                    .purgedAt(now)
                    .build();
        } catch (Exception ex) {
            recordDeletionMetric("all", "failure", startNanos);
            throw ex;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTombstoned(SearchEntityType entityType, Long entityId, Long incomingVersion) {
        if (!privacyProperties.isAntiResurrectionEnabled() || entityType == null || entityId == null) {
            return false;
        }

        Optional<SearchTombstone> tombstoneOpt = tombstoneRepository.findByEntityTypeAndEntityId(entityType, entityId);
        if (tombstoneOpt.isEmpty()) {
            return false;
        }

        SearchTombstone tombstone = tombstoneOpt.get();
        if (incomingVersion != null && incomingVersion > 0 && tombstone.getAggregateVersion() != null && tombstone.getAggregateVersion() > 0) {
            return incomingVersion <= tombstone.getAggregateVersion();
        }

        return true;
    }

    @Override
    @Transactional
    public int pruneExpiredTombstones() {
        LocalDateTime now = LocalDateTime.now();
        int pruned = tombstoneRepository.deleteExpiredTombstones(now);
        log.info("Pruned {} expired search deletion tombstones older than {}", pruned, now);
        return pruned;
    }

    private boolean deleteProjection(SearchEntityType entityType, Long entityId) {
        try {
            switch (entityType) {
                case JOB -> {
                    if (jobRepository.existsById(entityId)) {
                        jobRepository.deleteById(entityId);
                        return true;
                    }
                }
                case CANDIDATE -> {
                    if (candidateRepository.existsById(entityId)) {
                        candidateRepository.deleteById(entityId);
                        return true;
                    }
                }
                case COMPANY -> {
                    if (companyRepository.existsById(entityId)) {
                        companyRepository.deleteById(entityId);
                        return true;
                    }
                }
                case DOCUMENT, RECRUITMENT_CONTENT -> {
                    if (documentRepository.existsById(entityId)) {
                        documentRepository.deleteById(entityId);
                        return true;
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Non-fatal error deleting projection for {} id={}: {}", entityType, entityId, ex.getMessage());
        }
        return false;
    }

    private boolean deleteFromOpenSearch(SearchEntityType entityType, Long entityId) {
        OpenSearchClient client = clientProvider.getIfAvailable();
        if (client == null || !openSearchProperties.isEnabled()) {
            log.debug("OpenSearch disabled or offline. Simulated deletion for {} ID={}", entityType, entityId);
            return true;
        }

        IndexFamily family = resolveIndexFamily(entityType);
        String targetIndex = (family != null) ? family.getWriteAlias() : entityType.getCode() + "-search-v1";
        String docId = SearchDocumentId.of(entityType, entityId).getValue();

        try {
            client.delete(d -> d.index(targetIndex).id(docId));
            log.info("Deleted docId={} from OpenSearch index/alias={}", docId, targetIndex);
            return true;
        } catch (OpenSearchException e) {
            if (e.status() == 404) {
                log.debug("DocId={} already absent from OpenSearch (converged state)", docId);
                return true;
            }
            log.error("OpenSearch deletion failed for docId={}: {}", docId, e.getMessage());
            return false;
        } catch (Exception e) {
            log.error("Failed to delete docId={} from OpenSearch: {}", docId, e.getMessage());
            return false;
        }
    }

    private boolean invalidateCache(SearchEntityType entityType, Long tenantId) {
        if (cacheServiceProvider == null) return false;
        try {
            SearchCacheService cacheService = cacheServiceProvider.getIfAvailable();
            if (cacheService != null) {
                if (entityType != null) {
                    cacheService.evictByDomain(entityType.getCode(), tenantId);
                }
                if (tenantId != null) {
                    cacheService.evictByTenant(tenantId);
                }
                return true;
            }
        } catch (Exception ex) {
            log.warn("Cache eviction suppressed error: {}", ex.getMessage());
        }
        return false;
    }

    private void saveTombstone(SearchEntityType entityType, Long entityId, Long tenantId, String reason) {
        LocalDateTime now = LocalDateTime.now();
        SearchTombstone tombstone = tombstoneRepository.findByEntityTypeAndEntityId(entityType, entityId)
                .orElseGet(() -> SearchTombstone.builder()
                        .entityType(entityType)
                        .entityId(entityId)
                        .tenantId(tenantId)
                        .build());
        tombstone.setDeletedAt(now);
        tombstone.setExpiresAt(now.plusDays(privacyProperties.getTombstoneRetentionDays()));
        tombstone.setReason(reason);
        tombstoneRepository.save(tombstone);
    }

    private IndexFamily resolveIndexFamily(SearchEntityType entityType) {
        return switch (entityType) {
            case JOB -> IndexFamily.JOB;
            case CANDIDATE -> IndexFamily.CANDIDATE;
            case COMPANY -> IndexFamily.COMPANY;
            case DOCUMENT, RECRUITMENT_CONTENT -> IndexFamily.DOCUMENT;
        };
    }
}

