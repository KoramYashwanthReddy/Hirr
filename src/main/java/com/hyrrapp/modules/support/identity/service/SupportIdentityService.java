package com.hyrrapp.modules.support.identity.service;

import com.hyrrapp.modules.support.identity.dto.*;

import java.util.List;
import java.util.Optional;

public interface SupportIdentityService {

    SupportIdentitySummaryDto getSummary();

    List<SupportRoleCatalogDto> getRolesCatalog();

    List<SupportRoleAssignmentDto> getAssignments(String status, String role, String scopeType);

    Optional<SupportRoleAssignmentDto> getAssignmentById(String assignmentId);

    SupportRoleAssignmentDto createAssignment(CreateSupportAssignmentRequest request, String actingAdmin);

    Optional<SupportRoleAssignmentDto> updateAssignmentStatus(String assignmentId, UpdateSupportAssignmentStatusRequest request, String actingAdmin);

    List<SupportRoleAuditLogDto> getAuditHistory(String assignmentId);
}

