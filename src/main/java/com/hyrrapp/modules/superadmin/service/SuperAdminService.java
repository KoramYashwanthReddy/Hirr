package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.common.api.PageResponse;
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

    PageResponse<SuperAdminUserResponse> getUsers(String query, Pageable pageable);

    PageResponse<SuperAdminUserResponse> getSuspendedUsers(String query, Pageable pageable);

    SuperAdminUserResponse getUserById(Long id);

    /** Rich user detail — includes audit activity, computed stats. */
    UserDetailResponse getUserDetail(Long id);

    SuperAdminUserResponse updateUserStatus(Long id, UpdateStatusRequest request, String actorEmail);

    SuperAdminUserResponse updateUser(Long id, com.hyrrapp.modules.superadmin.dto.UpdateUserRequest request, String actorEmail);

    SuperAdminUserResponse createUser(com.hyrrapp.modules.superadmin.dto.CreateUserRequest request, String actorEmail);

    void deleteUser(Long id, String actorEmail);

    void purgeUser(Long id, String actorEmail);

    byte[] generateReport(com.hyrrapp.modules.superadmin.dto.ReportExportRequest request, String actorEmail);

    com.hyrrapp.common.api.PageResponse<com.hyrrapp.modules.superadmin.dto.ReportItemDto> getRecentReports(String query, String category, String format, String status, int page, int size);

    com.hyrrapp.modules.superadmin.dto.ReportItemDto createReport(com.hyrrapp.modules.superadmin.dto.ReportExportRequest request, String actorEmail);

    byte[] downloadReportContent(Long reportId, String requestedFormat);

    com.hyrrapp.modules.superadmin.dto.ReportItemDto regenerateReport(Long reportId, String actorEmail);

    void deleteReport(Long reportId);

    com.hyrrapp.modules.superadmin.dto.ReportItemDto getReportDetail(Long reportId);
}





