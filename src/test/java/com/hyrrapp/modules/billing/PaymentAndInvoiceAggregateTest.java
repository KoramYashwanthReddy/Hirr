package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.domain.event.InvoiceIssuedDomainEvent;
import com.hyrrapp.modules.billing.domain.event.PaymentSucceededDomainEvent;
import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.domain.model.*;
import com.hyrrapp.modules.billing.entity.InvoiceStatus;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.entity.RefundStatus;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 02: Payment, Invoice, and Refund Aggregate Unit Tests")
class PaymentAndInvoiceAggregateTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 1, 1, 12, 0);

    @Test
    @DisplayName("PaymentTransactionAggregate: Success transition emits event and sets status")
    void shouldHandlePaymentTransactionSuccess() {
        PaymentTransactionAggregate tx = PaymentTransactionAggregate.builder()
                .id(201L)
                .transactionNo("TXN-2026-001")
                .customer(CustomerReference.company(501L))
                .amount(Money.of(4999, "INR"))
                .provider(PaymentProviderType.RAZORPAY)
                .status(TransactionStatus.PENDING)
                .build();

        assertNotNull(tx);
        assertEquals(TransactionStatus.PENDING, tx.getStatus());

        tx.markSuccess("pay_razor_123", "sig_valid_abc", "{\"status\":\"captured\"}");

        assertEquals(TransactionStatus.SUCCEEDED, tx.getStatus());
        assertEquals("pay_razor_123", tx.getProviderPaymentId());
        assertEquals(1, tx.getDomainEvents().size());
        assertInstanceOf(PaymentSucceededDomainEvent.class, tx.getDomainEvents().get(0));
    }

    @Test
    @DisplayName("PaymentTransactionAggregate: Invariant rejects zero or negative amount")
    void shouldRejectNonPositivePaymentAmount() {
        assertThrows(InvalidDomainInvariantException.class, () ->
                PaymentTransactionAggregate.builder()
                        .transactionNo("TXN-001")
                        .customer(CustomerReference.company(501L))
                        .amount(Money.zero("INR"))
                        .build());
    }

    @Test
    @DisplayName("InvoiceAggregate: Invariant enforces totalAmount == subtotal + taxAmount")
    void shouldEnforceInvoiceTotalsInvariant() {
        // Mismatched total throws exception
        assertThrows(InvalidDomainInvariantException.class, () ->
                InvoiceAggregate.builder()
                        .id(301L)
                        .invoiceNumber("INV-2026-001")
                        .customer(CustomerReference.company(501L))
                        .subtotal(Money.of(1000, "INR"))
                        .taxAmount(Money.of(180, "INR"))
                        .totalAmount(Money.of(1500, "INR")) // Invalid: 1000 + 180 != 1500
                        .build());

        // Valid total succeeds
        InvoiceAggregate invoice = InvoiceAggregate.builder()
                .id(301L)
                .invoiceNumber("INV-2026-001")
                .customer(CustomerReference.company(501L))
                .subtotal(Money.of(1000, "INR"))
                .taxAmount(Money.of(180, "INR"))
                .totalAmount(Money.of(1180, "INR"))
                .build();

        assertNotNull(invoice);
        assertEquals(Money.of(1180, "INR"), invoice.getTotalAmount());

        invoice.emitIssuedEvent();
        assertEquals(1, invoice.getDomainEvents().size());
        assertInstanceOf(InvoiceIssuedDomainEvent.class, invoice.getDomainEvents().get(0));
    }

    @Test
    @DisplayName("InvoiceAggregate: Adding line item dynamically updates totals")
    void shouldUpdateTotalsWhenLineItemAdded() {
        InvoiceAggregate invoice = InvoiceAggregate.builder()
                .id(301L)
                .invoiceNumber("INV-2026-002")
                .customer(CustomerReference.company(501L))
                .subtotal(Money.zero("INR"))
                .taxAmount(Money.zero("INR"))
                .totalAmount(Money.zero("INR"))
                .build();

        InvoiceLineItem item = InvoiceLineItem.create("Pro Subscription", 1, Money.of(2000, "INR"), BigDecimal.valueOf(18));
        invoice.addLineItem(item);

        assertEquals(1, invoice.getLineItems().size());
        assertEquals(Money.of(2000, "INR"), invoice.getSubtotal());
        assertEquals(Money.of(360, "INR"), invoice.getTaxAmount());
        assertEquals(Money.of(2360, "INR"), invoice.getTotalAmount());
    }

    @Test
    @DisplayName("RefundAggregate: Invariant rejects refund exceeding requested amount")
    void shouldEnforceRefundAmountInvariants() {
        assertThrows(InvalidDomainInvariantException.class, () ->
                RefundAggregate.builder()
                        .id(401L)
                        .refundNo("REF-001")
                        .transactionId(201L)
                        .customer(CustomerReference.company(501L))
                        .requestedAmount(Money.of(1000, "INR"))
                        .refundedAmount(Money.of(1500, "INR")) // Exceeds requested
                        .build());

        RefundAggregate refund = RefundAggregate.builder()
                .id(401L)
                .refundNo("REF-001")
                .transactionId(201L)
                .customer(CustomerReference.company(501L))
                .requestedAmount(Money.of(1000, "INR"))
                .build();

        refund.approve();
        assertEquals(RefundStatus.PROCESSING, refund.getStatus());

        refund.completeRefund("rfnd_razor_999", Money.of(1000, "INR"));
        assertEquals(RefundStatus.SUCCEEDED, refund.getStatus());
        assertEquals(Money.of(1000, "INR"), refund.getRefundedAmount());
    }
}
