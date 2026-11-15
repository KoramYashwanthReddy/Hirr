package com.hyrrapp.modules.support.escalation.service;

import com.hyrrapp.modules.support.escalation.dto.*;
import com.hyrrapp.modules.support.sla.dto.SlaPolicyScope;
import com.hyrrapp.modules.support.sla.dto.SlaPolicyStatus;

import java.util.List;
import java.util.Optional;

public interface EscalationPolicyService {

    EscalationPolicyDto createPolicy(CreateEscalationPolicyRequest request, String actor);

    EscalationPolicyDto updatePolicy(String policyId, UpdateEscalationPolicyRequest request, String actor);

    Optional<EscalationPolicyDto> getPolicyById(String policyId);

    List<EscalationPolicyDto> listPolicies(SlaPolicyScope scope, SlaPolicyStatus status, String companyId);

    EscalationPolicyValidationResultDto validatePolicy(String policyId);

    EscalationPolicyDto activatePolicy(String policyId, String actor);

    EscalationPolicyDto deactivatePolicy(String policyId, String actor);

    Optional<EscalationPolicyDto> resolveApplicablePolicy(String priority, String severity, String category,
                                                          EscalationTriggerType triggerType, String companyId);
}

