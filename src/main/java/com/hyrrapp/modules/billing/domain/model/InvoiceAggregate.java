package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.event.InvoiceIssuedDomainEvent;
import com.hyrrapp.modules.billing.domain.event.SubscriptionDomainEvent;
import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.entity.InvoiceStatus;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Domain Aggregate Root representing an issued invoice with immutable financial totals.
 */
@Getter
@ToString
public class InvoiceAggregate {

    private final Long id;
    private final String invoiceNumber;
    private final Long subscriptionId;
    private final Long transactionId;
    private final CustomerReference customer;
    private String customerName;
    private String customerEmail;
    private String billingAddress;
    private final LocalDateTime invoiceDate;
    private LocalDateTime dueDate;
    private Money subtotal;
    private Money taxAmount;
    private Money totalAmount;
    private BigDecimal taxRate;
    private String taxLabel;
    private String paymentStatus;
    private InvoiceStatus status;
    private final List<InvoiceLineItem> lineItems = new ArrayList<>();
    private String pdfUrl;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private final List<SubscriptionDomainEvent> domainEvents = new ArrayList<>();

    @Builder(toBuilder = true)
    public InvoiceAggregate(Long id,
                            String invoiceNumber,
                            Long subscriptionId,
                            Long transactionId,
                            CustomerReference customer,
                            String customerName,
                            String customerEmail,
                            String billingAddress,
                            LocalDateTime invoiceDate,
                            LocalDateTime dueDate,
                            Money subtotal,
                            Money taxAmount,
                            Money totalAmount,
                            BigDecimal taxRate,
                            String taxLabel,
                            String paymentStatus,
                            InvoiceStatus status,
                            List<InvoiceLineItem> lineItems,
                            String pdfUrl,
                            LocalDateTime createdAt,
                            LocalDateTime updatedAt) {
        this.id = id;
        this.invoiceNumber = invoiceNumber;
        this.subscriptionId = subscriptionId;
        this.transactionId = transactionId;
        this.customer = customer;
        this.customerName = customerName;
        this.customerEmail = customerEmail;
        this.billingAddress = billingAddress;
        this.invoiceDate = (invoiceDate != null) ? invoiceDate : LocalDateTime.now();
        this.dueDate = dueDate;
        this.subtotal = (subtotal != null) ? subtotal : Money.zero("INR");
        this.taxAmount = (taxAmount != null) ? taxAmount : Money.zero("INR");
        this.totalAmount = (totalAmount != null) ? totalAmount : this.subtotal.add(this.taxAmount);
        this.taxRate = (taxRate != null) ? taxRate : BigDecimal.ZERO;
        this.taxLabel = (taxLabel != null) ? taxLabel : "GST";
        this.paymentStatus = (paymentStatus != null) ? paymentStatus : "PAID";
        this.status = (status != null) ? status : InvoiceStatus.ISSUED;
        if (lineItems != null) {
            this.lineItems.addAll(lineItems);
        }
        this.pdfUrl = pdfUrl;
        this.createdAt = (createdAt != null) ? createdAt : LocalDateTime.now();
        this.updatedAt = (updatedAt != null) ? updatedAt : LocalDateTime.now();

        validateInvariants();
    }

    public void validateInvariants() {
        if (invoiceNumber == null || invoiceNumber.isBlank()) {
            throw new InvalidDomainInvariantException("Invoice number cannot be empty");
        }
        if (customer == null) {
            throw new InvalidDomainInvariantException("Invoice must be associated with a CustomerReference");
        }
        if (subtotal == null || subtotal.isNegative()) {
            throw new InvalidDomainInvariantException("Invoice subtotal cannot be negative");
        }
        if (taxAmount == null || taxAmount.isNegative()) {
            throw new InvalidDomainInvariantException("Invoice tax amount cannot be negative");
        }
        if (totalAmount == null || totalAmount.isNegative()) {
            throw new InvalidDomainInvariantException("Invoice total amount cannot be negative");
        }
        if (!totalAmount.equals(subtotal.add(taxAmount))) {
            throw new InvalidDomainInvariantException(String.format(
                    "Invoice total %s must equal subtotal %s + tax %s", totalAmount, subtotal, taxAmount));
        }
    }

    public void addLineItem(InvoiceLineItem item) {
        if (item == null) {
            throw new InvalidDomainInvariantException("Cannot add null line item to invoice");
        }
        if (this.status == InvoiceStatus.VOID) {
            throw new InvalidDomainInvariantException("Cannot add line item to void invoice");
        }
        this.lineItems.add(item);
        this.subtotal = this.subtotal.add(item.getSubtotal());
        this.taxAmount = this.taxAmount.add(item.getTaxAmount());
        this.totalAmount = this.subtotal.add(this.taxAmount);
        this.updatedAt = LocalDateTime.now();
    }

    public void markPaid() {
        this.paymentStatus = "PAID";
        this.status = InvoiceStatus.PAID;
        this.updatedAt = LocalDateTime.now();
    }

    public void voidInvoice(String reason) {
        this.status = InvoiceStatus.VOID;
        this.paymentStatus = "VOID";
        this.updatedAt = LocalDateTime.now();
    }

    public void emitIssuedEvent() {
        this.domainEvents.add(new InvoiceIssuedDomainEvent(
                this.id,
                this.invoiceNumber,
                this.customer,
                this.totalAmount));
    }

    public List<InvoiceLineItem> getLineItems() {
        return Collections.unmodifiableList(lineItems);
    }

    public List<SubscriptionDomainEvent> getDomainEvents() {
        return Collections.unmodifiableList(domainEvents);
    }

    public void clearDomainEvents() {
        this.domainEvents.clear();
    }
}
