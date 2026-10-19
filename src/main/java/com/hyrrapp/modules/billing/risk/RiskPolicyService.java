package com.hyrrapp.modules.billing.risk;

import com.hyrrapp.modules.billing.risk.dto.CreateRiskPolicyRequest;
import com.hyrrapp.modules.billing.risk.dto.RiskPolicyDto;
import com.hyrrapp.modules.billing.risk.dto.UpdateRiskPolicyRequest;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface RiskPolicyService {

    RiskPolicyDto getActivePolicy();

    List<RiskPolicyDto> getAllPolicies();

    RiskPolicyDto getPolicyById(String policyId);

    RiskPolicyDto createPolicy(CreateRiskPolicyRequest request, Authentication auth);

    RiskPolicyDto updatePolicy(String policyId, UpdateRiskPolicyRequest request, Authentication auth);

    RiskPolicyDto publishPolicy(String policyId, Authentication auth);

    RiskPolicyDto retirePolicy(String policyId, Authentication auth);

    RiskPolicyDto validatePolicy(String policyId);
}
