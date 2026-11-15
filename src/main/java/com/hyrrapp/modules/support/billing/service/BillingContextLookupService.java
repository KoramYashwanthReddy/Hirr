package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.support.billing.dto.InvoiceInvestigationDto;
import com.hyrrapp.modules.support.billing.dto.PaymentInvestigationDto;

import java.util.List;

public interface BillingContextLookupService {

    List<PaymentInvestigationDto> getPaymentsBySubscription(Long subscriptionId);

    PaymentInvestigationDto getPaymentByTransactionId(Long transactionId);

    PaymentInvestigationDto getPaymentByTransactionNo(String transactionNo);

    List<InvoiceInvestigationDto> getInvoicesBySubscription(Long subscriptionId);

    InvoiceInvestigationDto getInvoiceById(Long invoiceId);

    InvoiceInvestigationDto getInvoiceByNumber(String invoiceNumber);
}

