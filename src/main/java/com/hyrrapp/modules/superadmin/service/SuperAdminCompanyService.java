package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.*;
import org.springframework.data.domain.Pageable;

public interface SuperAdminCompanyService {

    SuperAdminCompanyResponse createCompany(CreateCompanyRequest request, String actorEmail);

    SuperAdminCompanyResponse createCompany(CreateCompanyRequest request, org.springframework.web.multipart.MultipartFile[] files, String[] docTypes, String actorEmail);

    PageResponse<SuperAdminCompanyResponse> getCompanies(String query, String status, String verification,
                                                         String industry, String location, Pageable pageable);

    SuperAdminCompanyResponse getCompanyById(Long id);

    SuperAdminCompanyResponse updateCompany(Long id, UpdateCompanyRequest request, String actorEmail);

    SuperAdminCompanyResponse updateCompanyStatus(Long id, String status, String actorEmail);

    SuperAdminCompanyResponse toggleVerification(Long id, String actorEmail);

    void deleteCompany(Long id, String actorEmail);

    SuperAdminCompanyResponse restoreCompany(Long id, String actorEmail);

    void purgeCompany(Long id, String actorEmail);

    CompanyStatsResponse getCompanyStats();

    void contactCompany(Long id, ContactCompanyRequest request, String actorEmail);

    CompanyTeamResponse getCompanyTeam(Long companyId, String role, String status, String search, Pageable pageable);

    CompanyJobsSubtabResponse getCompanyJobs(Long companyId, String status, String type, String location, String search, Pageable pageable);

    CompanyApplicationsSubtabResponse getCompanyApplications(Long companyId, String search, Pageable pageable);

    java.util.List<CompanyActivityResponse> getCompanyActivity(Long companyId);

    java.util.List<CompanyReportResponse> getCompanyReports(Long companyId);

    java.util.List<java.util.Map<String, Object>> getCompanyInterviews(Long companyId);

    java.util.List<java.util.Map<String, Object>> getCompanyDocuments(Long companyId);

    java.util.Map<String, Object> getCompanySubscription(Long companyId);
}
