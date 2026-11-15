package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.InvoiceVerificationDto;
import com.hyrrapp.modules.support.billing.dto.IssuePaymentReceiptRequest;
import com.hyrrapp.modules.support.billing.dto.ReceiptVerificationDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface InvoiceReceiptVerificationService {

    InvoiceVerificationDto verifyInvoice(Long invoiceId, UserPrincipal principal);

    InvoiceVerificationDto getInvoiceByTransactionId(Long transactionId, UserPrincipal principal);

    ReceiptVerificationDto verifyReceipt(Long receiptId, UserPrincipal principal);

    ReceiptVerificationDto getReceiptByTransactionId(Long transactionId, UserPrincipal principal);

    ReceiptVerificationDto issueOrRegenerateReceipt(IssuePaymentReceiptRequest request, UserPrincipal principal);

    Page<ReceiptVerificationDto> searchReceipts(String status, String query, Pageable pageable, UserPrincipal principal);
}

