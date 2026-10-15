package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.VerificationSlaPolicyDto;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.VerificationSlaPolicy;

import java.util.List;

public interface VerificationSlaPolicyService {

    void ensureDefaultPoliciesInitialized();

    List<VerificationSlaPolicyDto> getAllPolicies();

    VerificationSlaPolicy getPolicyByKey(String key);

    VerificationSlaPolicy resolvePolicyForCase(CompanyVerificationCase vCase);

    VerificationSlaPolicyDto savePolicy(VerificationSlaPolicyDto dto, User actor);
}
