package com.hyrrapp.modules.support.ai.evaluation.service;

import com.hyrrapp.modules.support.ai.evaluation.dto.AiFallbackPolicyDto;

import java.util.List;

public interface AiFallbackOrchestrationService {
    List<AiFallbackPolicyDto> getAllFallbackPolicies();
    AiFallbackPolicyDto updateFallbackPolicy(String policyId, String fallbackStrategy);
    String executeFallback(String operationType, String ticketReference, String strategy, String reason);
}

