package com.hyrrapp.modules.support.improvement.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.improvement.dto.AttachEvidenceRequest;
import com.hyrrapp.modules.support.improvement.dto.EvidenceReferenceDto;

import java.util.List;

public interface EvidenceIntegrationService {

    EvidenceReferenceDto attachEvidence(String planId, AttachEvidenceRequest request, UserPrincipal principal);

    List<EvidenceReferenceDto> getEvidenceByPlan(String planId, UserPrincipal principal);
}

