package com.hyrrapp.modules.support.ai.evaluation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.evaluation.dto.AiEvaluationPolicyDto;
import com.hyrrapp.modules.support.ai.evaluation.dto.CreateEvaluationPolicyRequest;
import com.hyrrapp.modules.support.ai.evaluation.dto.UpdateEvaluationPolicyRequest;

import java.util.List;

public interface AiConfidencePolicyService {
    List<AiEvaluationPolicyDto> getAllPolicies();
    List<AiEvaluationPolicyDto> getPoliciesByOperation(String operationType);
    AiEvaluationPolicyDto getPolicy(String policyId);
    AiEvaluationPolicyDto getActivePolicyForOperation(String operationType, String companyId);
    AiEvaluationPolicyDto createPolicy(CreateEvaluationPolicyRequest request, UserPrincipal principal);
    AiEvaluationPolicyDto updatePolicy(String policyId, UpdateEvaluationPolicyRequest request, UserPrincipal principal);
    AiEvaluationPolicyDto submitForApproval(String policyId, UserPrincipal principal);
    AiEvaluationPolicyDto approvePolicy(String policyId, UserPrincipal principal);
    AiEvaluationPolicyDto activatePolicy(String policyId, UserPrincipal principal);
    AiEvaluationPolicyDto retirePolicy(String policyId, UserPrincipal principal);
}

