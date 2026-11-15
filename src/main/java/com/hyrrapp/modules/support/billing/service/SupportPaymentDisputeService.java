package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface SupportPaymentDisputeService {
    PaymentDisputeResponse createDispute(CreatePaymentDisputeRequest request, UserPrincipal principal);
    PaymentDisputeResponse getDisputeById(Long id, UserPrincipal principal);
    PaymentDisputeResponse getDisputeByReference(String reference, UserPrincipal principal);
    Page<PaymentDisputeResponse> searchDisputes(String status, String category, String priority, Long transactionId, String query, Pageable pageable, UserPrincipal principal);
    PaymentDisputeResponse updateDispute(Long id, UpdatePaymentDisputeRequest request, UserPrincipal principal);
    PaymentDisputeResponse resolveDispute(Long id, ResolvePaymentDisputeRequest request, UserPrincipal principal);
    RefundDisputeEvidenceDto addEvidence(Long disputeId, RefundDisputeEvidenceDto evidenceDto, UserPrincipal principal);
    List<RefundDisputeEvidenceDto> getDisputeEvidence(Long disputeId, UserPrincipal principal);
    RefundDisputeNoteDto addNote(Long disputeId, CreateRefundDisputeNoteRequest noteRequest, UserPrincipal principal);
    List<RefundDisputeNoteDto> getDisputeNotes(Long disputeId, UserPrincipal principal);
}
