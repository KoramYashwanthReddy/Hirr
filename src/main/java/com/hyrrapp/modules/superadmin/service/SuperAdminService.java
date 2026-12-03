package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.dto.CreateAdminRequest;
import com.hyrrapp.modules.superadmin.dto.SuperAdminDashboardResponse;
import com.hyrrapp.modules.superadmin.dto.SuperAdminUserResponse;
import com.hyrrapp.modules.superadmin.dto.UpdateStatusRequest;
import com.hyrrapp.modules.superadmin.dto.UserDetailResponse;
import org.springframework.data.domain.Pageable;

public interface SuperAdminService {

    SuperAdminDashboardResponse getDashboardMetrics();

    PageResponse<SuperAdminUserResponse> getAdmins(String query, Pageable pageable);

    SuperAdminUserResponse getAdminById(Long id);

    SuperAdminUserResponse createAdmin(CreateAdminRequest request, String actorEmail);

    SuperAdminUserResponse updateAdminStatus(Long id, UpdateStatusRequest request, String actorEmail);

    SuperAdminUserResponse removeAdminRole(Long id, String actorEmail);

    boolean checkEmailExists(String email);

    PageResponse<SuperAdminUserResponse> getUsers(String query, Pageable pageable);

    PageResponse<SuperAdminUserResponse> getSuspendedUsers(String query, Pageable pageable);

    PageResponse<SuperAdminUserResponse> getDeletedUsers(String query, Pageable pageable);

    SuperAdminUserResponse getUserById(Long id);

    /** Rich user detail — includes audit activity, computed stats. */
    UserDetailResponse getUserDetail(Long id);

    java.util.List<com.hyrrapp.modules.application.dto.JobApplicationResponse> getUserApplications(Long userId);

    java.util.List<com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse> getUserJobs(Long userId);

    java.util.List<Object> getUserInterviews(Long userId);

    java.util.List<Object> getUserSavedJobs(Long userId);

    java.util.List<Object> getUserEducation(Long userId);

    java.util.List<Object> getUserExperience(Long userId);

    java.util.List<Object> getUserDocuments(Long userId);

    java.util.List<AuditLogResponse> getUserActivityLogs(Long userId);

    SuperAdminUserResponse updateUserStatus(Long id, UpdateStatusRequest request, String actorEmail);

    SuperAdminUserResponse updateUser(Long id, com.hyrrapp.modules.superadmin.dto.UpdateUserRequest request, String actorEmail);

    SuperAdminUserResponse createUser(com.hyrrapp.modules.superadmin.dto.CreateUserRequest request, String actorEmail);

    void deleteUser(Long id, String actorEmail);

    SuperAdminUserResponse restoreUser(Long id, String actorEmail);

    void purgeUser(Long id, String actorEmail);

    byte[] generateReport(com.hyrrapp.modules.superadmin.dto.ReportExportRequest request, String actorEmail);

    com.hyrrapp.common.api.PageResponse<com.hyrrapp.modules.superadmin.dto.ReportItemDto> getRecentReports(String query, String category, String format, String status, int page, int size);

    com.hyrrapp.modules.superadmin.dto.ReportItemDto createReport(com.hyrrapp.modules.superadmin.dto.ReportExportRequest request, String actorEmail);

    byte[] downloadReportContent(Long reportId, String requestedFormat);

    com.hyrrapp.modules.superadmin.dto.ReportItemDto regenerateReport(Long reportId, String actorEmail);

    void deleteReport(Long reportId);

    com.hyrrapp.modules.superadmin.dto.ReportItemDto getReportDetail(Long reportId);
}





