package com.hyrrapp.modules.support.trustsafety.evidence.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.AccessGrantResponse;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.CreateAccessGrantRequest;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.RevokeAccessGrantRequest;

import java.util.List;

public interface ConfidentialityAccessService {

    AccessGrantResponse createAccessGrant(Long investigationId, CreateAccessGrantRequest request, UserPrincipal principal);

    List<AccessGrantResponse> getGrantsByInvestigationId(Long investigationId, UserPrincipal principal);

    AccessGrantResponse revokeAccessGrant(Long grantId, RevokeAccessGrantRequest request, UserPrincipal principal);

    boolean hasActiveGrant(Long investigationId, Long evidenceId, Long userId, String operation);
}

