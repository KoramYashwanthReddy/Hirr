package com.hyrrapp.search.backfill;

import com.hyrrapp.search.document.CandidateSearchDocumentMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class CandidateHistoricalExtractor implements HistoricalDataExtractor<CandidateSearchProjection> {

    private final CandidateSearchProjectionRepository repository;
    private final CandidateSearchDocumentMapper mapper;

    @Override
    public IndexFamily getSupportedFamily() {
        return IndexFamily.CANDIDATE;
    }

    @Override
    public List<CandidateSearchProjection> extractBatch(Long lastProcessedId, int batchSize) {
        Long cursor = (lastProcessedId != null && lastProcessedId >= 0) ? lastProcessedId : 0L;
        return repository.findByIdGreaterThanOrderByIdAsc(cursor, PageRequest.of(0, batchSize));
    }

    @Override
    public Long extractId(CandidateSearchProjection record) {
        return record != null ? record.getId() : null;
    }

    @Override
    public boolean isEligible(CandidateSearchProjection record) {
        if (record == null || record.getId() == null || record.getUserId() == null) {
            return false;
        }
        if (record.getFullName() == null || record.getFullName().isBlank()) {
            return false;
        }
        // Candidates must be searchable and have public profile to be indexed into public search
        return Boolean.TRUE.equals(record.getSearchable()) && Boolean.TRUE.equals(record.getPublicProfile());
    }

    @Override
    public SearchDocumentEnvelope mapToDocument(CandidateSearchProjection record) {
        return mapper.toDocument(record);
    }
}

