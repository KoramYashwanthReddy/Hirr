package com.hyrrapp.search.service;

import com.hyrrapp.search.dto.ReindexResponse;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;

public interface SearchIndexingService {

    void indexJob(JobSearchProjection job);

    void deleteJob(Long jobId);

    void indexCompany(CompanySearchProjection company);

    void deleteCompany(Long companyId);

    void indexCandidate(CandidateSearchProjection candidate);

    void deleteCandidate(Long candidateId);

    ReindexResponse reindexAll(String entityType);

    boolean processInboxEvent(String eventId, String eventType, String aggregateId, String payload);
}
