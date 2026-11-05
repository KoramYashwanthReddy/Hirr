package com.hyrrapp.search.retrieval;

import com.hyrrapp.search.api.SearchExecutionUnavailableException;
import com.hyrrapp.search.api.SearchRequestValidationException;
import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CategoryResultDto;
import com.hyrrapp.search.dto.FacetBucket;
import com.hyrrapp.search.navigation.FacetGroupDto;
import com.hyrrapp.search.navigation.SearchFacetDefinition;
import com.hyrrapp.search.navigation.SearchFacetRegistry;
import com.hyrrapp.search.planning.DomainExecutionPlan;
import com.hyrrapp.search.reliability.BulkheadCapacityExceededException;
import com.hyrrapp.search.reliability.CircuitBreakerOpenException;
import com.hyrrapp.search.reliability.SearchBulkhead;
import com.hyrrapp.search.reliability.SearchCircuitBreaker;
import com.hyrrapp.search.reliability.SearchRetryExecutor;
import com.hyrrapp.search.reliability.BoundedRetryPolicy;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.opensearch.client.opensearch._types.aggregations.Aggregate;
import org.opensearch.client.opensearch._types.aggregations.StringTermsBucket;
import org.opensearch.client.opensearch.core.SearchRequest;
import org.opensearch.client.opensearch.core.SearchResponse;
import org.opensearch.client.opensearch.core.search.Hit;
import org.opensearch.client.opensearch.core.search.TotalHitsRelation;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Full-text multi-field OpenSearch retrieval engine for HUSP (Modules 20 & 22).
 *
 * <p>Executes bounded, tenant-safe {@link SearchRequest} queries constructed by
 * {@link OpenSearchMultiFieldQueryBuilder}, maps hits into approved public DTOs
 * via {@link OpenSearchHitResultMapper}, and extracts bounded, authorization-safe
 * facet aggregations via {@link SearchFacetRegistry}. Never fabricates results or
 * empty facets on cluster or aggregation failures.
 */
@Slf4j
@Service
public class OpenSearchMultiFieldRetrievalEngine {

    private final OpenSearchMultiFieldQueryBuilder queryBuilder;
    private final OpenSearchHitResultMapper hitMapper;
    private final OpenSearchProperties openSearchProperties;
    private final ObjectProvider<OpenSearchClient> openSearchClientProvider;
    private final SearchFacetRegistry facetRegistry;
    private final ObjectProvider<com.hyrrapp.search.observability.SearchOperationMetrics> operationMetricsProvider;
    private final ObjectProvider<SearchCircuitBreaker> circuitBreakerProvider;
    private final ObjectProvider<SearchBulkhead> bulkheadProvider;
    private final ObjectProvider<SearchRetryExecutor> retryExecutorProvider;

    private volatile OpenSearchClient clientOverride;

    public OpenSearchMultiFieldRetrievalEngine(
            OpenSearchMultiFieldQueryBuilder queryBuilder,
            OpenSearchHitResultMapper hitMapper,
            OpenSearchProperties openSearchProperties,
            ObjectProvider<OpenSearchClient> openSearchClientProvider) {
        this(queryBuilder, hitMapper, openSearchProperties, openSearchClientProvider, new SearchFacetRegistry(), null, null, null, null);
    }

    public OpenSearchMultiFieldRetrievalEngine(
            OpenSearchMultiFieldQueryBuilder queryBuilder,
            OpenSearchHitResultMapper hitMapper,
            OpenSearchProperties openSearchProperties,
            ObjectProvider<OpenSearchClient> openSearchClientProvider,
            SearchFacetRegistry facetRegistry) {
        this(queryBuilder, hitMapper, openSearchProperties, openSearchClientProvider, facetRegistry, null, null, null, null);
    }

    public OpenSearchMultiFieldRetrievalEngine(
            OpenSearchMultiFieldQueryBuilder queryBuilder,
            OpenSearchHitResultMapper hitMapper,
            OpenSearchProperties openSearchProperties,
            ObjectProvider<OpenSearchClient> openSearchClientProvider,
            SearchFacetRegistry facetRegistry,
            ObjectProvider<com.hyrrapp.search.observability.SearchOperationMetrics> operationMetricsProvider) {
        this(queryBuilder, hitMapper, openSearchProperties, openSearchClientProvider, facetRegistry, operationMetricsProvider, null, null, null);
    }

    @Autowired
    public OpenSearchMultiFieldRetrievalEngine(
            OpenSearchMultiFieldQueryBuilder queryBuilder,
            OpenSearchHitResultMapper hitMapper,
            OpenSearchProperties openSearchProperties,
            ObjectProvider<OpenSearchClient> openSearchClientProvider,
            SearchFacetRegistry facetRegistry,
            ObjectProvider<com.hyrrapp.search.observability.SearchOperationMetrics> operationMetricsProvider,
            ObjectProvider<SearchCircuitBreaker> circuitBreakerProvider,
            ObjectProvider<SearchBulkhead> bulkheadProvider,
            ObjectProvider<SearchRetryExecutor> retryExecutorProvider) {
        this.queryBuilder = queryBuilder;
        this.hitMapper = hitMapper;
        this.openSearchProperties = openSearchProperties;
        this.openSearchClientProvider = openSearchClientProvider;
        this.facetRegistry = facetRegistry;
        this.operationMetricsProvider = operationMetricsProvider;
        this.circuitBreakerProvider = circuitBreakerProvider;
        this.bulkheadProvider = bulkheadProvider;
        this.retryExecutorProvider = retryExecutorProvider;
    }

    /**
     * Allows test harnesses to bind or clear an explicit {@link OpenSearchClient} instance.
     */
    public void setClientOverride(OpenSearchClient clientOverride) {
        this.clientOverride = clientOverride;
    }

    /**
     * Returns true when OpenSearch retrieval is enabled and a client instance is available.
     */
    public boolean isOpenSearchRetrievalActive() {
        if (clientOverride != null) {
            return true;
        }
        return openSearchProperties.isEnabled() && openSearchClientProvider.getIfAvailable() != null;
    }

    /**
     * Executes a multi-field OpenSearch query for a single validated domain entity type.
     */
    public CategoryResultDto retrieveDomain(SearchEntityType entityType, ValidatedSearchCriteria criteria) {
        return retrieveDomain(entityType, criteria, criteria != null ? criteria.getActiveDomainPlan() : null);
    }

    /**
     * Executes a multi-field OpenSearch query for a single validated domain entity type using
     * pre-planned {@link DomainExecutionPlan} parameters when supplied (Module 24).
     */
    public CategoryResultDto retrieveDomain(
            SearchEntityType entityType,
            ValidatedSearchCriteria criteria,
            DomainExecutionPlan domainPlan) {

        long startNanos = System.nanoTime();
        String correlationId = criteria != null ? criteria.getCorrelationId() : "unknown";

        // 1. Construct safe, bounded SearchRequest (enforces alias lifecycle, field catalog, sort, facets, and tenant/role rules)
        SearchRequest searchRequest = queryBuilder.buildSearchRequest(entityType, criteria, domainPlan);

        // 2. Resolve active OpenSearchClient
        OpenSearchClient client = resolveClient();
        if (client == null) {
            logOperationalOutcome(correlationId, entityType, "FAILED", elapsedMs(startNanos), 0, "CLIENT_UNAVAILABLE");
            throw new SearchExecutionUnavailableException(
                    "OpenSearch retrieval engine is not active for entity type '" + entityType.getCode() + "'"
            );
        }

        // 3. Fault Isolation: Circuit Breaker and Bulkhead Concurrency Guards (Module 48)
        SearchCircuitBreaker circuitBreaker = circuitBreakerProvider != null ? circuitBreakerProvider.getIfAvailable() : null;
        if (circuitBreaker != null && !circuitBreaker.allowExecution()) {
            logOperationalOutcome(correlationId, entityType, "FAILED", elapsedMs(startNanos), 0, "CIRCUIT_BREAKER_OPEN");
            throw new CircuitBreakerOpenException("opensearch");
        }

        SearchBulkhead bulkhead = bulkheadProvider != null ? bulkheadProvider.getIfAvailable() : null;
        if (bulkhead != null && !bulkhead.tryAcquire()) {
            logOperationalOutcome(correlationId, entityType, "FAILED", elapsedMs(startNanos), 0, "BULKHEAD_CAPACITY_EXCEEDED");
            throw new BulkheadCapacityExceededException("opensearch");
        }

        try {
            SearchResponse<SearchDocumentEnvelope> response;
            SearchRetryExecutor retryExecutor = retryExecutorProvider != null ? retryExecutorProvider.getIfAvailable() : null;
            if (retryExecutor != null) {
                BoundedRetryPolicy domainRetryPolicy = null;
                if (domainPlan != null && domainPlan.getTimeoutMs() > 0) {
                    domainRetryPolicy = BoundedRetryPolicy.builder()
                            .totalBudgetMs(domainPlan.getTimeoutMs())
                            .build();
                }
                response = retryExecutor.executeWithException(
                        entityType.getCode(),
                        domainRetryPolicy,
                        () -> client.search(searchRequest, SearchDocumentEnvelope.class)
                );
            } else {
                response = client.search(searchRequest, SearchDocumentEnvelope.class);
            }

            if (circuitBreaker != null) {
                circuitBreaker.recordSuccess();
            }

            long durationMs = elapsedMs(startNanos);

            if (response == null || response.hits() == null) {
                logOperationalOutcome(correlationId, entityType, "FAILED", durationMs, 0, "MALFORMED_RESPONSE");
                throw new SearchExecutionUnavailableException("Search execution returned an unreadable response structure");
            }

            if (Boolean.TRUE.equals(response.timedOut())) {
                logOperationalOutcome(correlationId, entityType, "FAILED", durationMs, 0, "OPENSEARCH_QUERY_TIMED_OUT");
                throw new SearchExecutionUnavailableException("Search query timed out before completion");
            }

            List<Hit<SearchDocumentEnvelope>> rawHits = response.hits().hits() != null
                    ? response.hits().hits()
                    : List.of();

            List<?> mappedItems = switch (entityType) {
                case JOB -> hitMapper.mapJobHits(rawHits);
                case COMPANY -> hitMapper.mapCompanyHits(rawHits);
                case CANDIDATE -> hitMapper.mapCandidateHits(rawHits);
                case DOCUMENT -> hitMapper.mapDocumentHits(rawHits, criteria.getEffectiveTenantId());
                default -> throw new SearchExecutionUnavailableException(
                        "Unsupported retrieval entity type '" + entityType.getCode() + "'"
                );
            };

            long reportedTotal = response.hits().total() != null
                    ? response.hits().total().value()
                    : mappedItems.size();
            boolean countExact = response.hits().total() == null
                    || response.hits().total().relation() != TotalHitsRelation.Gte;

            // If post-mapping eligibility/privacy checks filtered out any invalid hits, adjust total safely
            if (rawHits.size() > mappedItems.size()) {
                long filteredOut = rawHits.size() - mappedItems.size();
                reportedTotal = Math.max(mappedItems.size(), reportedTotal - filteredOut);
            }

            // 3. Extract and validate requested facet aggregations (never misreport failed aggregations as empty facets)
            List<String> expectedFacets = domainPlan != null
                    ? domainPlan.getApplicableFacets()
                    : criteria.getRequestedFacets();
            Map<String, FacetGroupDto> extractedFacets = extractFacetGroups(entityType, expectedFacets, response);

            int page = criteria.getPage();
            int size = criteria.getSize();
            int totalPages = size > 0 ? (int) Math.ceil((double) reportedTotal / size) : 0;
            boolean hasMore = ((long) (page + 1) * size) < reportedTotal;

            logOperationalOutcome(correlationId, entityType, "SUCCESS", durationMs, mappedItems.size(), "NONE");

            if (operationMetricsProvider != null && operationMetricsProvider.getIfAvailable() != null) {
                long duration = System.nanoTime() - startNanos;
                operationMetricsProvider.getIfAvailable().recordRetrieval(entityType.getCode(), "opensearch", mappedItems.isEmpty(), duration);
            }

            return CategoryResultDto.builder()
                    .items(mappedItems)
                    .total(reportedTotal)
                    .page(page)
                    .size(size)
                    .totalPages(totalPages)
                    .hasMore(hasMore)
                    .countExact(countExact)
                    .facets(extractedFacets.isEmpty() ? null : extractedFacets)
                    .build();

        } catch (AccessDeniedException | SearchRequestValidationException | SearchExecutionUnavailableException ex) {
            if (circuitBreaker != null) {
                circuitBreaker.recordFailure(ex);
            }
            throw ex;
        } catch (SocketTimeoutException ex) {
            if (circuitBreaker != null) {
                circuitBreaker.recordFailure(ex);
            }
            if (operationMetricsProvider != null && operationMetricsProvider.getIfAvailable() != null) {
                operationMetricsProvider.getIfAvailable().recordOpenSearchError("timeout");
            }
            logOperationalOutcome(correlationId, entityType, "FAILED", elapsedMs(startNanos), 0, "SOCKET_TIMEOUT");
            throw new SearchExecutionUnavailableException("Search execution timed out while communicating with search engine");
        } catch (OpenSearchException ex) {
            if (circuitBreaker != null) {
                circuitBreaker.recordFailure(ex);
            }
            if (operationMetricsProvider != null && operationMetricsProvider.getIfAvailable() != null) {
                operationMetricsProvider.getIfAvailable().recordOpenSearchError("cluster_error");
            }
            logOperationalOutcome(correlationId, entityType, "FAILED", elapsedMs(startNanos), 0, "OPENSEARCH_ENGINE_ERROR");
            throw new SearchExecutionUnavailableException("Search engine rejected or failed to execute the query");
        } catch (IOException ex) {
            if (circuitBreaker != null) {
                circuitBreaker.recordFailure(ex);
            }
            if (operationMetricsProvider != null && operationMetricsProvider.getIfAvailable() != null) {
                operationMetricsProvider.getIfAvailable().recordOpenSearchError("connection_refused");
            }
            logOperationalOutcome(correlationId, entityType, "FAILED", elapsedMs(startNanos), 0, "TRANSPORT_IO_ERROR");
            throw new SearchExecutionUnavailableException("Search engine transport communication failed");
        } catch (Exception ex) {
            if (circuitBreaker != null) {
                circuitBreaker.recordFailure(ex);
            }
            if (operationMetricsProvider != null && operationMetricsProvider.getIfAvailable() != null) {
                operationMetricsProvider.getIfAvailable().recordOpenSearchError("unmapped");
            }
            logOperationalOutcome(correlationId, entityType, "FAILED", elapsedMs(startNanos), 0, "UNEXPECTED_RETRIEVAL_ERROR");
            throw new SearchExecutionUnavailableException("Unexpected failure during search retrieval execution");
        } finally {
            if (bulkhead != null) {
                bulkhead.release();
            }
        }
    }

    private Map<String, FacetGroupDto> extractFacetGroups(
            SearchEntityType entityType,
            List<String> requestedFacets,
            SearchResponse<SearchDocumentEnvelope> response) {

        List<SearchFacetDefinition> expectedDefs = facetRegistry.getFacetsForEntity(entityType, requestedFacets);
        if (expectedDefs.isEmpty()) {
            return Map.of();
        }

        Map<String, Aggregate> rawAggs = response.aggregations();
        if (rawAggs == null) {
            throw new SearchExecutionUnavailableException("Search engine failed to return requested facet aggregations");
        }

        Map<String, FacetGroupDto> groups = new LinkedHashMap<>();
        for (SearchFacetDefinition def : expectedDefs) {
            String key = def.getPublicFacetKey();
            Aggregate agg = rawAggs.get(key);
            if (agg == null || !agg.isSterms()) {
                throw new SearchExecutionUnavailableException(
                        "Facet aggregation '" + key + "' failed or returned an incompatible aggregation structure"
                );
            }

            List<StringTermsBucket> rawBuckets = agg.sterms().buckets() != null
                    && agg.sterms().buckets().array() != null
                    ? agg.sterms().buckets().array()
                    : List.of();

            int limit = Math.min(def.getMaxBuckets(), SearchFacetRegistry.MAX_BUCKETS_PER_FACET);
            List<FacetBucket> mappedBuckets = new ArrayList<>();
            for (StringTermsBucket b : rawBuckets) {
                if (b == null || b.key() == null || b.key().isBlank() || b.docCount() <= 0) {
                    continue;
                }
                String formattedKey = def.isUppercaseBucketKeys()
                        ? b.key().trim().toUpperCase(Locale.ROOT)
                        : b.key().trim();
                mappedBuckets.add(FacetBucket.builder()
                        .key(formattedKey)
                        .label(formattedKey)
                        .count(b.docCount())
                        .build());
                if (mappedBuckets.size() >= limit) {
                    break;
                }
            }

            groups.put(key, FacetGroupDto.builder()
                    .facetKey(key)
                    .label(def.getDisplayLabel())
                    .maxBuckets(limit)
                    .buckets(List.copyOf(mappedBuckets))
                    .build());
        }

        return groups;
    }

    private OpenSearchClient resolveClient() {
        if (clientOverride != null) {
            return clientOverride;
        }
        if (!openSearchProperties.isEnabled()) {
            return null;
        }
        return openSearchClientProvider.getIfAvailable();
    }

    private long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    /**
     * Logs strictly sanitized operational telemetry (correlationId, domain, outcome, durationMs, hitCount, failureCategory)
     * without ever recording raw queries, JWTs, personal data, or internal query DSL (Module 20 Section 11).
     */
    private void logOperationalOutcome(
            String correlationId,
            SearchEntityType entityType,
            String outcome,
            long durationMs,
            int hitCount,
            String failureCategory) {
        if ("SUCCESS".equals(outcome)) {
            log.info("HUSP Search Retrieval [correlationId={}, domain={}, outcome={}, durationMs={}, hits={}]",
                    correlationId, entityType != null ? entityType.getCode() : "unknown", outcome, durationMs, hitCount);
        } else {
            log.warn("HUSP Search Retrieval Failure [correlationId={}, domain={}, outcome={}, durationMs={}, failureCategory={}]",
                    correlationId, entityType != null ? entityType.getCode() : "unknown", outcome, durationMs, failureCategory);
        }
    }
}
