package com.hyrrapp.modules.support.audit.service;

import com.hyrrapp.modules.support.audit.dto.*;
import com.hyrrapp.modules.support.audit.entity.FindingCategory;
import com.hyrrapp.modules.support.audit.entity.FindingSeverity;
import com.hyrrapp.modules.support.audit.entity.FindingVerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface SupportAuditService {

    SupportAuditRunDto getLatestAuditRun();

    SupportAuditSummaryDto getAuditSummary();

    List<SupportAuditRunDto> listAuditRuns();

    SupportAuditRunDto getAuditRun(String runId);

    Page<SupportAuditFindingDto> searchFindings(
            String runId,
            FindingSeverity severity,
            FindingCategory category,
            FindingVerificationStatus verificationStatus,
            String component,
            Pageable pageable
    );

    ArchitectureInventoryDto getRepositoryInventory();

    ArchitectureOverviewDto getArchitectureOverview();

    SupportAuditRunDto triggerAuditRun(TriggerAuditRequest request, String triggeredBy);
}

