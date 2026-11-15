package com.hyrrapp.modules.support.technical.verification.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.verification.dto.AddRegressionEvidenceRequest;
import com.hyrrapp.modules.support.technical.verification.dto.RegressionEvidenceResponse;
import com.hyrrapp.modules.support.technical.verification.dto.ReviewRegressionEvidenceRequest;

import java.util.List;

public interface RegressionEvidenceService {

    RegressionEvidenceResponse addEvidence(Long resolutionId, AddRegressionEvidenceRequest request, UserPrincipal principal);

    RegressionEvidenceResponse reviewEvidence(Long resolutionId, String evidenceReference, ReviewRegressionEvidenceRequest request, UserPrincipal principal);

    List<RegressionEvidenceResponse> getEvidenceForResolution(Long resolutionId);
}

