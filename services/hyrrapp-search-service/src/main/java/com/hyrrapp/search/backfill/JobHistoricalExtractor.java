package com.hyrrapp.search.backfill;

import com.hyrrapp.search.document.JobSearchDocumentMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class JobHistoricalExtractor implements HistoricalDataExtractor<JobSearchProjection> {

    private final JobSearchProjectionRepository repository;
    private final JobSearchDocumentMapper mapper;

    @Override
    public IndexFamily getSupportedFamily() {
        return IndexFamily.JOB;
    }

    @Override
    public List<JobSearchProjection> extractBatch(Long lastProcessedId, int batchSize) {
        Long cursor = (lastProcessedId != null && lastProcessedId >= 0) ? lastProcessedId : 0L;
        return repository.findByIdGreaterThanOrderByIdAsc(cursor, PageRequest.of(0, batchSize));
    }

    @Override
    public Long extractId(JobSearchProjection record) {
        return record != null ? record.getId() : null;
    }

    @Override
    public boolean isEligible(JobSearchProjection record) {
        if (record == null || record.getId() == null) {
            return false;
        }
        if (record.getTitle() == null || record.getTitle().isBlank()) {
            return false;
        }
        String status = record.getStatus() != null ? record.getStatus().trim().toUpperCase() : "ACTIVE";
        // Deleted, archived, or withdrawn jobs are skipped during historical backfill
        return !"DELETED".equals(status) && !"ARCHIVED".equals(status) && !"WITHDRAWN".equals(status);
    }

    @Override
    public SearchDocumentEnvelope mapToDocument(JobSearchProjection record) {
        return mapper.toDocument(record);
    }
}

