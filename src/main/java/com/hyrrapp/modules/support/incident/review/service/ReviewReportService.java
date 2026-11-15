package com.hyrrapp.modules.support.incident.review.service;

import com.hyrrapp.modules.support.incident.review.dto.ReviewReportApprovalRequest;
import com.hyrrapp.modules.support.incident.review.dto.ReviewReportVersionResponse;
import com.hyrrapp.modules.support.incident.review.dto.SaveReportDraftRequest;
import com.hyrrapp.modules.support.incident.review.dto.SubmitReportForApprovalRequest;

import java.util.List;

public interface ReviewReportService {

    ReviewReportVersionResponse saveReportDraft(Long reviewId, SaveReportDraftRequest request, String actorUserId);

    ReviewReportVersionResponse submitReportForApproval(Long reviewId, SubmitReportForApprovalRequest request, String actorUserId);

    ReviewReportVersionResponse processReportApproval(Long reviewId, ReviewReportApprovalRequest request, String actorUserId);

    ReviewReportVersionResponse getLatestReport(Long reviewId);

    List<ReviewReportVersionResponse> getReportVersionHistory(Long reviewId);

    ReviewReportVersionResponse getReportByVersion(Long reviewId, Integer versionNumber);
}

