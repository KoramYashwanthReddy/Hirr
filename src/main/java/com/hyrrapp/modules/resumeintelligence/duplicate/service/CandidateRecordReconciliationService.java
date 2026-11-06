package com.hyrrapp.modules.resumeintelligence.duplicate.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.duplicate.dto.CandidateReconciliationRequest;
import com.hyrrapp.modules.resumeintelligence.duplicate.dto.CandidateReconciliationResultDto;

public interface CandidateRecordReconciliationService {

    /**
     * Executes safe, transactional reconciliation of a merged candidate into a canonical candidate record.
     * Preserves recruitment relationships (applications, interviews, documents, skills) and marks the
     * merged account as reconciled without destructive hard deletion.
     */
    CandidateReconciliationResultDto reconcileCandidates(
            UserPrincipal principal,
            Long caseId,
            CandidateReconciliationRequest request);
}

