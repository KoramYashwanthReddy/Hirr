package com.hyrrapp.modules.support.trustsafety.evidence.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.IntegrityVerificationResultResponse;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.VerifyIntegrityRequest;

import java.util.List;

public interface EvidenceIntegrityService {

    IntegrityVerificationResultResponse verifyEvidenceIntegrity(Long evidenceId, VerifyIntegrityRequest request, UserPrincipal principal);

    List<IntegrityVerificationResultResponse> getIntegrityHistory(Long evidenceId, UserPrincipal principal);
}

