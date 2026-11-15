package com.hyrrapp.modules.support.technical.verification.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.verification.dto.*;

import java.util.List;

public interface ResolutionApprovalService {

    TechnicalResolutionResponse approveResolution(Long resolutionId, ApproveResolutionRequest request, UserPrincipal principal);

    TechnicalResolutionResponse rejectResolution(Long resolutionId, RejectResolutionRequest request, UserPrincipal principal);

    TechnicalResolutionResponse reopenResolution(Long resolutionId, ReopenResolutionRequest request, UserPrincipal principal);

    List<ResolutionReviewResponse> getReviews(Long resolutionId);

    List<ResolutionReopenResponse> getReopens(Long resolutionId);
}

