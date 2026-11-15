package com.hyrrapp.modules.support.technical.verification.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.verification.dto.RecordVerificationExecutionRequest;
import com.hyrrapp.modules.support.technical.verification.dto.VerificationExecutionResponse;

import java.util.List;

public interface VerificationExecutionService {

    VerificationExecutionResponse recordExecution(Long planId, String criterionReference, RecordVerificationExecutionRequest request, UserPrincipal principal);

    List<VerificationExecutionResponse> getExecutionsForCriterion(Long planId, String criterionReference);

    List<VerificationExecutionResponse> getExecutionsForPlan(Long planId);
}

