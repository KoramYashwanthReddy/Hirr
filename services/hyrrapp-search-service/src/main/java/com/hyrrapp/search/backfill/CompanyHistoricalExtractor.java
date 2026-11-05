package com.hyrrapp.search.backfill;

import com.hyrrapp.search.document.CompanySearchDocumentMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class CompanyHistoricalExtractor implements HistoricalDataExtractor<CompanySearchProjection> {

    private final CompanySearchProjectionRepository repository;
    private final CompanySearchDocumentMapper mapper;

    @Override
    public IndexFamily getSupportedFamily() {
        return IndexFamily.COMPANY;
    }

    @Override
    public List<CompanySearchProjection> extractBatch(Long lastProcessedId, int batchSize) {
        Long cursor = (lastProcessedId != null && lastProcessedId >= 0) ? lastProcessedId : 0L;
        return repository.findByIdGreaterThanOrderByIdAsc(cursor, PageRequest.of(0, batchSize));
    }

    @Override
    public Long extractId(CompanySearchProjection record) {
        return record != null ? record.getId() : null;
    }

    @Override
    public boolean isEligible(CompanySearchProjection record) {
        if (record == null || record.getId() == null) {
            return false;
        }
        if (record.getName() == null || record.getName().isBlank()) {
            return false;
        }
        String status = record.getStatus() != null ? record.getStatus().trim().toUpperCase() : "ACTIVE";
        return !"DELETED".equals(status) && !"ARCHIVED".equals(status);
    }

    @Override
    public SearchDocumentEnvelope mapToDocument(CompanySearchProjection record) {
        return mapper.toDocument(record);
    }
}

