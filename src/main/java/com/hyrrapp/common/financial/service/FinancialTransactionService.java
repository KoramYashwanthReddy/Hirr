package com.hyrrapp.common.financial.service;

import com.hyrrapp.common.financial.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;

import java.util.List;
import java.util.Map;

public interface FinancialTransactionService {

    FinancialCatalogDto getCatalog();

    FinancialSummaryDto getSummary(UserPrincipal principal);

    List<FinancialTransactionDto> listTransactions(String status, String provider, Long companyId, UserPrincipal principal);

    FinancialTransactionDto getTransaction(String transactionReference, UserPrincipal principal);

    FinancialTransactionDto initiatePayment(InitiatePaymentRequest request, UserPrincipal principal);

    FinancialTransactionDto updateTransactionStatus(String transactionReference, UpdateTransactionStatusRequest request, UserPrincipal principal);

    Map<String, Object> processWebhookEvent(ProcessWebhookRequest request, UserPrincipal principal);

    FinancialRefundOperationDto requestRefund(String transactionReference, RequestRefundRequest request, UserPrincipal principal);

    FinancialRefundOperationDto approveRefund(String transactionReference, String refundReference, ApproveRefundRequest request, UserPrincipal principal);

    List<FinancialRefundOperationDto> getRefunds(String transactionReference, UserPrincipal principal);

    FinancialAdjustmentDto createAdjustment(String transactionReference, CreateFinancialAdjustmentRequest request, UserPrincipal principal);

    List<FinancialAdjustmentDto> getAdjustments(String transactionReference, UserPrincipal principal);

    FinancialReconciliationRunDto triggerReconciliation(TriggerReconciliationRequest request, UserPrincipal principal);

    List<FinancialReconciliationRunDto> getReconciliationRuns(UserPrincipal principal);

    List<FinancialReconciliationRecordDto> getReconciliationRecords(String runReference, String outcome, UserPrincipal principal);

    FinancialReconciliationRecordDto resolveDiscrepancy(String recordId, ResolveDiscrepancyRequest request, UserPrincipal principal);

    List<FinancialAuditLedgerDto> getAuditLedger(String transactionReference, UserPrincipal principal);

    Map<String, Object> generateReconciliationReport(String runReference, UserPrincipal principal);
}

