package com.hyrrapp.modules.support.trustsafety.appeals.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TrustSafetyAppealReviewService {

    Page<AppealResponse> getAppealsQueue(String status, String category, String reviewerId, Pageable pageable);

    AppealResponse assignReviewer(Long appealId, AssignReviewerRequest request, UserPrincipal principal);

    ConflictDeclarationResponse declareConflict(Long appealId, DeclareConflictRequest request, UserPrincipal principal);

    AppealResponse requestAdditionalInformation(Long appealId, RequestAdditionalAppealInfoRequest request, UserPrincipal principal);

    AppealResponse decideAppeal(Long appealId, DecideAppealRequest request, UserPrincipal principal);

    AppealResponse executeAppealFollowUp(Long appealId, ExecuteAppealFollowUpRequest request, UserPrincipal principal);
}

