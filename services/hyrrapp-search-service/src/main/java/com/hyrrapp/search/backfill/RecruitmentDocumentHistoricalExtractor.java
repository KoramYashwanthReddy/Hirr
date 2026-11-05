package com.hyrrapp.search.backfill;

import com.hyrrapp.search.document.RecruitmentDocumentSearchDocumentMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.model.RecruitmentDocumentSearchProjection;
import com.hyrrapp.search.repository.RecruitmentDocumentSearchProjectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class RecruitmentDocumentHistoricalExtractor implements HistoricalDataExtractor<RecruitmentDocumentSearchProjection> {

    private final RecruitmentDocumentSearchProjectionRepository repository;
    private final RecruitmentDocumentSearchDocumentMapper mapper;

    @Override
    public IndexFamily getSupportedFamily() {
        return IndexFamily.DOCUMENT;
    }

    @Override
    public List<RecruitmentDocumentSearchProjection> extractBatch(Long lastProcessedId, int batchSize) {
        Long cursor = (lastProcessedId != null && lastProcessedId >= 0) ? lastProcessedId : 0L;
        return repository.findByIdGreaterThanOrderByIdAsc(cursor, PageRequest.of(0, batchSize));
    }

    @Override
    public Long extractId(RecruitmentDocumentSearchProjection record) {
        return record != null ? record.getId() : null;
    }

    @Override
    public boolean isEligible(RecruitmentDocumentSearchProjection record) {
        if (record == null || record.getId() == null) {
            return false;
        }
        if (record.getTitle() == null || record.getTitle().isBlank()) {
            return false;
        }
        // Inactive documents are skipped during historical backfill
        return !Boolean.FALSE.equals(record.getIsActive());
    }

    @Override
    public SearchDocumentEnvelope mapToDocument(RecruitmentDocumentSearchProjection record) {
        return mapper.toDocument(record);
    }
}

