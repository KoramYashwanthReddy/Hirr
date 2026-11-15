package com.hyrrapp.modules.support.trustsafety.recruitment.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.RecordAllegationRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.RecruitmentAllegationResponse;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.UpdateAllegationStatusRequest;

import java.util.List;

public interface RecruitmentAllegationService {

    RecruitmentAllegationResponse recordAllegation(Long investigationId, RecordAllegationRequest request, UserPrincipal principal);

    List<RecruitmentAllegationResponse> getAllegationsByInvestigationId(Long investigationId, UserPrincipal principal);

    RecruitmentAllegationResponse updateAllegationStatus(Long investigationId, Long allegationId, UpdateAllegationStatusRequest request, UserPrincipal principal);
}

