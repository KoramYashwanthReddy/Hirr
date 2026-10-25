package com.hyrrapp.search.engine;

import com.hyrrapp.search.dto.*;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;

import java.util.List;

public interface SearchEngine {

    List<JobSearchResultDto> searchJobs(
            String query,
            String location,
            String workMode,
            String employmentType,
            String experienceLevel,
            String department,
            String skills,
            String company,
            Long companyId,
            Integer salaryMin,
            Integer salaryMax,
            Boolean easyApply,
            String sort,
            int page,
            int size
    );

    long countJobs(
            String query,
            String location,
            String workMode,
            String employmentType,
            String experienceLevel,
            String department,
            String skills,
            String company,
            Long companyId,
            Integer salaryMin,
            Integer salaryMax,
            Boolean easyApply
    );

    List<CompanySearchResultDto> searchCompanies(
            String query,
            String industry,
            String location,
            int page,
            int size
    );

    long countCompanies(String query, String industry, String location);

    List<CandidateSearchResultDto> searchCandidates(
            String query,
            String location,
            String skills,
            Integer minExperience,
            int page,
            int size
    );

    long countCandidates(String query, String location, String skills, Integer minExperience);

    FacetResponse getFacets(Long companyId);

    SearchSuggestionsResponse getSuggestions(String query, boolean includeCandidates);

    void indexJob(JobSearchProjection job);

    void deleteJob(Long jobId);

    void indexCompany(CompanySearchProjection company);

    void deleteCompany(Long companyId);

    void indexCandidate(CandidateSearchProjection candidate);

    void deleteCandidate(Long candidateId);
}
