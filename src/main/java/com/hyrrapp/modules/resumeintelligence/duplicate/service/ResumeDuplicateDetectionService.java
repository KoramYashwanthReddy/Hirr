package com.hyrrapp.modules.resumeintelligence.duplicate.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.duplicate.dto.*;
import com.hyrrapp.modules.resumeintelligence.duplicate.entity.CandidateReconciliationAuditEntity;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateCategory;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ResumeDuplicateDetectionService {

    /**
     * Evaluates whether an existing resume document represents a duplicate of an existing
     * document or candidate record across the platform.
     */
    DuplicateDetectionResultDto evaluateDocumentDuplicate(UserPrincipal principal, Long documentId);

    /**
     * Evaluates raw uploaded file bytes prior to final persistence.
     */
    DuplicateDetectionResultDto evaluateUploadedBytes(UserPrincipal principal, byte[] fileBytes, String filename);

    /**
     * Performs a privacy-safe pre-upload check for candidate self-service.
     */
    CandidatePreUploadCheckResponse preUploadCheck(UserPrincipal principal, CandidatePreUploadCheckRequest request);

    /**
     * Lists duplicate review cases for authorized reviewers (Admin, SuperAdmin, Recruiter).
     */
    Page<DuplicateCaseSummaryDto> listCases(
            UserPrincipal principal,
            DuplicateReviewStatus status,
            DuplicateCategory category,
            String search,
            Pageable pageable);

    /**
     * Retrieves full case detail and candidate comparison for a duplicate review case.
     */
    DuplicateCaseDetailDto getCaseDetail(UserPrincipal principal, Long caseId);

    /**
     * Submits an authorized review decision on a duplicate case.
     */
    DuplicateCaseDetailDto reviewCase(UserPrincipal principal, Long caseId, DuplicateReviewActionRequest request);

    /**
     * Retrieves the audit history for a specific duplicate case.
     */
    List<CandidateReconciliationAuditEntity> getCaseAuditHistory(UserPrincipal principal, Long caseId);
}

