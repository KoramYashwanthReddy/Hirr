package com.hyrrapp.search.privacy;

import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.RecruitmentDocumentSearchProjection;
import com.hyrrapp.search.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SearchDataDeletionService Unit Tests (Module 44)")
class SearchDataDeletionServiceTest {

    @Mock
    private SearchTombstoneRepository tombstoneRepository;

    @Mock
    private ObjectProvider<OpenSearchClient> clientProvider;

    @Mock
    private JobSearchProjectionRepository jobRepository;

    @Mock
    private CandidateSearchProjectionRepository candidateRepository;

    @Mock
    private CompanySearchProjectionRepository companyRepository;

    @Mock
    private RecruitmentDocumentSearchProjectionRepository documentRepository;

    @Mock
    private RecentSearchHistoryRepository recentSearchHistoryRepository;

    @Mock
    private PopularSearchQueryRepository popularSearchQueryRepository;

    @Mock
    private ObjectProvider<SearchCacheService> cacheServiceProvider;

    @Mock
    private SearchCacheService cacheService;

    @Captor
    private ArgumentCaptor<SearchTombstone> tombstoneCaptor;

    private OpenSearchProperties openSearchProperties;
    private CanonicalIndexRegistry indexRegistry;
    private SearchPrivacyProperties privacyProperties;
    private DefaultSearchDataDeletionService deletionService;

    @BeforeEach
    void setUp() {
        openSearchProperties = new OpenSearchProperties();
        openSearchProperties.setEnabled(false); // simulated mode

        indexRegistry = new CanonicalIndexRegistry();
        privacyProperties = new SearchPrivacyProperties();
        privacyProperties.setTombstoneRetentionDays(90);
        privacyProperties.setAntiResurrectionEnabled(true);

        lenient().when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);

        deletionService = new DefaultSearchDataDeletionService(
                tombstoneRepository,
                clientProvider,
                openSearchProperties,
                indexRegistry,
                jobRepository,
                candidateRepository,
                companyRepository,
                documentRepository,
                recentSearchHistoryRepository,
                popularSearchQueryRepository,
                cacheServiceProvider,
                privacyProperties
        );
    }

    @Test
    @DisplayName("Should execute entity deletion, create tombstone, remove projection and evict cache")
    void shouldExecuteEntityDeletion() {
        when(jobRepository.existsById(501L)).thenReturn(true);
        when(tombstoneRepository.findByEntityTypeAndEntityId(SearchEntityType.JOB, 501L))
                .thenReturn(Optional.empty());

        DeletionOutcome outcome = deletionService.deleteEntity(
                SearchEntityType.JOB, 501L, 10L, 5L, "JOB_CLOSED"
        );

        assertThat(outcome).isNotNull();
        assertThat(outcome.getEntityType()).isEqualTo("job");
        assertThat(outcome.getEntityId()).isEqualTo(501L);
        assertThat(outcome.getTenantId()).isEqualTo(10L);
        assertThat(outcome.isProjectionDeleted()).isTrue();
        assertThat(outcome.isTombstoneCreated()).isTrue();
        assertThat(outcome.isCacheEvicted()).isTrue();

        verify(jobRepository).deleteById(501L);
        verify(tombstoneRepository).save(tombstoneCaptor.capture());
        SearchTombstone savedTombstone = tombstoneCaptor.getValue();
        assertThat(savedTombstone.getEntityId()).isEqualTo(501L);
        assertThat(savedTombstone.getEntityType()).isEqualTo(SearchEntityType.JOB);
        assertThat(savedTombstone.getAggregateVersion()).isEqualTo(5L);
        assertThat(savedTombstone.getReason()).isEqualTo("JOB_CLOSED");

        verify(cacheService).evictByDomain("job", 10L);
        verify(cacheService).evictByTenant(10L);
    }

    @Test
    @DisplayName("Should detect tombstone and reject stale event resurrection")
    void shouldDetectTombstoneAndPreventResurrection() {
        SearchTombstone tombstone = SearchTombstone.builder()
                .entityType(SearchEntityType.JOB)
                .entityId(501L)
                .tenantId(10L)
                .aggregateVersion(5L)
                .deletedAt(LocalDateTime.now().minusHours(1))
                .expiresAt(LocalDateTime.now().plusDays(90))
                .build();

        when(tombstoneRepository.findByEntityTypeAndEntityId(SearchEntityType.JOB, 501L))
                .thenReturn(Optional.of(tombstone));

        // Event with older or equal version (stale replay) must be identified as tombstoned
        assertThat(deletionService.isTombstoned(SearchEntityType.JOB, 501L, 3L)).isTrue();
        assertThat(deletionService.isTombstoned(SearchEntityType.JOB, 501L, 5L)).isTrue();

        // Non-existent entity must not be tombstoned
        when(tombstoneRepository.findByEntityTypeAndEntityId(SearchEntityType.JOB, 999L))
                .thenReturn(Optional.empty());
        assertThat(deletionService.isTombstoned(SearchEntityType.JOB, 999L, 1L)).isFalse();
    }

    @Test
    @DisplayName("Should execute GDPR user erasure: purge search history, candidate profile, and caches")
    void shouldExecuteUserGdprErasure() {
        CandidateSearchProjection candidate = CandidateSearchProjection.builder()
                .id(777L)
                .userId(123L)
                .fullName("John Doe")
                .build();

        when(candidateRepository.findByUserId(123L)).thenReturn(Optional.of(candidate));
        when(candidateRepository.existsById(777L)).thenReturn(true);

        UserPurgeOutcome outcome = deletionService.purgeUserData(123L, "USER_REQUESTED_DELETION");

        assertThat(outcome).isNotNull();
        assertThat(outcome.getUserId()).isEqualTo(123L);
        assertThat(outcome.isSearchHistoryPurged()).isTrue();
        assertThat(outcome.isCandidateProfileDeleted()).isTrue();
        assertThat(outcome.isCacheEvicted()).isTrue();
        assertThat(outcome.getAuditReference()).startsWith("GDPR-PURGE-");

        verify(recentSearchHistoryRepository).deleteByUserId(123L);
        verify(candidateRepository).deleteById(777L);
        verify(cacheService).evictByDomain("candidate", null);
    }

    @Test
    @DisplayName("Should execute tenant purge: remove all jobs, documents, company profile and tenant caches")
    void shouldExecuteTenantPurge() {
        JobSearchProjection job1 = JobSearchProjection.builder().id(101L).companyId(99L).build();
        JobSearchProjection job2 = JobSearchProjection.builder().id(102L).companyId(99L).build();
        when(jobRepository.findByCompanyId(99L)).thenReturn(List.of(job1, job2));

        RecruitmentDocumentSearchProjection doc = RecruitmentDocumentSearchProjection.builder().id(201L).companyId(99L).build();
        when(documentRepository.findByCompanyId(99L)).thenReturn(List.of(doc));

        when(companyRepository.existsById(99L)).thenReturn(true);

        TenantPurgeOutcome outcome = deletionService.purgeTenantData(99L, "TENANT_OFFBOARDED");

        assertThat(outcome).isNotNull();
        assertThat(outcome.getTenantId()).isEqualTo(99L);
        assertThat(outcome.getDeletedJobsCount()).isEqualTo(2);
        assertThat(outcome.getDeletedDocumentsCount()).isEqualTo(1);
        assertThat(outcome.isCompanyDeleted()).isTrue();
        assertThat(outcome.isPopularQueriesDeleted()).isTrue();
        assertThat(outcome.isCacheEvicted()).isTrue();

        verify(jobRepository).deleteByCompanyId(99L);
        verify(documentRepository).deleteAll(List.of(doc));
        verify(companyRepository).deleteById(99L);
        verify(popularSearchQueryRepository).deleteByTenantId(99L);
        verify(cacheService).evictByTenant(99L);
    }

    @Test
    @DisplayName("Should prune expired tombstones past retention period")
    void shouldPruneExpiredTombstones() {
        when(tombstoneRepository.deleteExpiredTombstones(any(LocalDateTime.class))).thenReturn(42);

        int pruned = deletionService.pruneExpiredTombstones();
        assertThat(pruned).isEqualTo(42);
        verify(tombstoneRepository).deleteExpiredTombstones(any(LocalDateTime.class));
    }
}

