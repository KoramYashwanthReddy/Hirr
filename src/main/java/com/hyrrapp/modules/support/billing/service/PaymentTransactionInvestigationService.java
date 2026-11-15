package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface PaymentTransactionInvestigationService {

    TransactionInvestigationStatsResponse getStats(UserPrincipal principal);

    Page<TransactionDetailResponse> searchTransactions(String status, Long customerId, Long subscriptionId, String query, Pageable pageable, UserPrincipal principal);

    TransactionDetailResponse getTransactionDetail(Long transactionId, UserPrincipal principal);

    TransactionDetailResponse getTransactionByNo(String transactionNo, UserPrincipal principal);

    List<DuplicateTransactionCandidateDto> findDuplicateCandidates(Long transactionId, UserPrincipal principal);

    TransactionInvestigationResponse createInvestigation(CreateTransactionInvestigationRequest request, UserPrincipal principal);

    TransactionInvestigationResponse getInvestigationById(Long investigationId, UserPrincipal principal);

    List<TransactionInvestigationResponse> getInvestigationsByTransactionId(Long transactionId, UserPrincipal principal);

    Page<TransactionInvestigationResponse> searchInvestigations(String status, String category, String discrepancyType, String query, Pageable pageable, UserPrincipal principal);

    TransactionInvestigationResponse updateInvestigation(Long investigationId, UpdateTransactionInvestigationRequest request, UserPrincipal principal);

    TransactionInvestigationResponse resolveInvestigation(Long investigationId, ResolveTransactionInvestigationRequest request, UserPrincipal principal);

    InvestigationNoteResponse addInvestigationNote(Long investigationId, CreateInvestigationNoteRequest request, UserPrincipal principal);

    List<InvestigationNoteResponse> getInvestigationNotes(Long investigationId, UserPrincipal principal);

    List<TransactionInvestigationEventResponse> getInvestigationEvents(Long investigationId, UserPrincipal principal);
}

