package com.hyrrapp.governance.service;

import com.hyrrapp.governance.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.governance.model.GovernanceAuditLog;

import java.util.List;

public interface AuditIntegrityService {

    String computeHash(GovernanceAuditLog record, String previousHash);

    AuditIntegrityVerificationResultDto verifyIntegrity(List<GovernanceAuditLog> logs);

    String sanitizeMetadata(String rawMetadata);

    byte[] exportToCsv(List<GovernanceAuditLog> logs);

    String escapeCsvCell(String value);
}
