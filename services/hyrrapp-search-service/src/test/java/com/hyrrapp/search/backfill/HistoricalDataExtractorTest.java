package com.hyrrapp.search.backfill;

import com.hyrrapp.search.document.CandidateSearchDocumentMapper;
import com.hyrrapp.search.document.JobSearchDocumentMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 12: Historical Data Extractor & Keyset Pagination Test")
class HistoricalDataExtractorTest {

    @Mock
    private CandidateSearchProjectionRepository candidateRepo;
    @Mock
    private JobSearchProjectionRepository jobRepo;

    private final CandidateSearchDocumentMapper candidateMapper = new CandidateSearchDocumentMapper();
    private final JobSearchDocumentMapper jobMapper = new JobSearchDocumentMapper();

    @Test
    @DisplayName("Candidate extractor passes keyset cursor and bounded pageable to repository")
    void testCandidateExtractorKeysetPagination() {
        CandidateHistoricalExtractor extractor = new CandidateHistoricalExtractor(candidateRepo, candidateMapper);

        CandidateSearchProjection c1 = CandidateSearchProjection.builder().id(101L).userId(1L).fullName("Alice").build();
        CandidateSearchProjection c2 = CandidateSearchProjection.builder().id(105L).userId(2L).fullName("Bob").build();

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        when(candidateRepo.findByIdGreaterThanOrderByIdAsc(eq(100L), pageableCaptor.capture()))
                .thenReturn(List.of(c1, c2));

        List<CandidateSearchProjection> batch = extractor.extractBatch(100L, 50);

        assertThat(batch).hasSize(2);
        assertThat(extractor.extractId(batch.get(1))).isEqualTo(105L);
        assertThat(extractor.getSupportedFamily()).isEqualTo(IndexFamily.CANDIDATE);

        Pageable captured = pageableCaptor.getValue();
        assertThat(captured.getPageSize()).isEqualTo(50);
        assertThat(captured.getPageNumber()).isEqualTo(0);
    }

    @Test
    @DisplayName("Candidate extractor defaults null or negative cursor to 0L")
    void testCandidateExtractorDefaultCursor() {
        CandidateHistoricalExtractor extractor = new CandidateHistoricalExtractor(candidateRepo, candidateMapper);

        ArgumentCaptor<Long> cursorCaptor = ArgumentCaptor.forClass(Long.class);
        when(candidateRepo.findByIdGreaterThanOrderByIdAsc(cursorCaptor.capture(), eq(PageRequest.of(0, 100))))
                .thenReturn(List.of());

        extractor.extractBatch(null, 100);
        assertThat(cursorCaptor.getValue()).isEqualTo(0L);

        extractor.extractBatch(-5L, 100);
        assertThat(cursorCaptor.getValue()).isEqualTo(0L);
    }

    @Test
    @DisplayName("Job extractor maps projection to canonical envelope correctly")
    void testJobExtractorMapping() {
        JobHistoricalExtractor extractor = new JobHistoricalExtractor(jobRepo, jobMapper);

        JobSearchProjection job = JobSearchProjection.builder()
                .id(501L)
                .title("Staff Cloud Architect")
                .companyId(42L)
                .companyName("Cloud Inc")
                .status("ACTIVE")
                .build();

        SearchDocumentEnvelope envelope = extractor.mapToDocument(job);

        assertThat(envelope).isNotNull();
        assertThat(envelope.getId()).isEqualTo("job:501");
        assertThat(envelope.getEntityType()).isEqualTo(SearchEntityType.JOB);
        assertThat(envelope.getCompanyId()).isEqualTo(42L);
        assertThat(envelope.getTitle()).isEqualTo("Staff Cloud Architect");
    }
}

