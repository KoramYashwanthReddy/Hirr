package com.hyrrapp.modules.support.attachment.service;

import com.hyrrapp.modules.support.attachment.dto.*;

import java.util.List;

public interface SupportEvidenceRetentionService {

    void recordEvidence(SupportAttachmentEvidenceDto evidence);

    List<SupportAttachmentEvidenceDto> getAttachmentEvidence(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope
    );

    List<SupportAttachmentEvidenceDto> getTicketEvidence(
            String ticketReference,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope
    );

    AttachmentIntegrityVerificationResponse verifyAttachmentIntegrity(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope
    );

    AttachmentRetentionDetailsResponse getAttachmentRetentionDetails(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope
    );

    AttachmentRetentionDetailsResponse applyRetentionHold(
            String attachmentId,
            ApplyRetentionHoldRequest request,
            Long callerUserId,
            String callerEmail,
            String callerName,
            String callerRole,
            String companyScope
    );

    AttachmentRetentionDetailsResponse removeRetentionHold(
            String attachmentId,
            String reason,
            Long callerUserId,
            String callerEmail,
            String callerName,
            String callerRole,
            String companyScope
    );

    List<SupportRetentionPolicyDto> listRetentionPolicies(String companyScope);

    SupportRetentionPolicyDto getRetentionPolicy(String policyId, String companyScope);

    SupportRetentionPolicyDto createRetentionPolicy(CreateRetentionPolicyRequest request, String companyScope);

    SupportRetentionPolicyDto updateRetentionPolicy(String policyId, UpdateRetentionPolicyRequest request, String companyScope);

    SupportRetentionPolicyDto resolvePolicyForAttachment(SupportAttachmentDto attachment);

    void registerAttachment(SupportAttachmentDto attachment);

    RetentionEvaluationBatchResult evaluateAndProcessRetentionExpiry(int batchLimit, String companyScope);
}
