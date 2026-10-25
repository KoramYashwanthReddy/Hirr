package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.modules.superadmin.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;

import java.util.List;

public interface AuditIntegrityAndComplianceService {

    String computeHash(SuperAdminAuditLog log, String previousHash);

    AuditIntegrityVerificationResultDto verifyIntegrity(List<SuperAdminAuditLog> logs);

    String sanitizeMetadata(String rawMetadata);

    byte[] exportToCsv(List<SuperAdminAuditLog> logs);

    String escapeCsvCell(String value);
}
