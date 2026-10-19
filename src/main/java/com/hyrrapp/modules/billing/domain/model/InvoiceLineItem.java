package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Value object representing an immutable line item on a billing invoice.
 */
@Getter
@ToString
@EqualsAndHashCode
@Builder
public final class InvoiceLineItem {

    private final String description;
    private final int quantity;
    private final Money unitPrice;
    private final Money subtotal;
    private final BigDecimal taxRate;
    private final Money taxAmount;
    private final Money totalAmount;

    public InvoiceLineItem(String description, int quantity, Money unitPrice, Money subtotal,
                           BigDecimal taxRate, Money taxAmount, Money totalAmount) {
        if (description == null || description.isBlank()) {
            throw new InvalidDomainInvariantException("Invoice line item description cannot be empty");
        }
        if (quantity <= 0) {
            throw new InvalidDomainInvariantException("Invoice line item quantity must be positive, got: " + quantity);
        }
        if (unitPrice == null) {
            throw new InvalidDomainInvariantException("Invoice line item unitPrice cannot be null");
        }

        this.description = description.trim();
        this.quantity = quantity;
        this.unitPrice = unitPrice;

        Money calculatedSubtotal = unitPrice.multiply(quantity);
        this.subtotal = (subtotal != null) ? subtotal : calculatedSubtotal;

        this.taxRate = (taxRate != null) ? taxRate : BigDecimal.ZERO;
        if (this.taxRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidDomainInvariantException("Tax rate cannot be negative, got: " + this.taxRate);
        }

        Money calculatedTax = this.subtotal.multiply(this.taxRate.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        this.taxAmount = (taxAmount != null) ? taxAmount : calculatedTax;
        this.totalAmount = (totalAmount != null) ? totalAmount : this.subtotal.add(this.taxAmount);
    }

    public static InvoiceLineItem create(String description, int quantity, Money unitPrice, BigDecimal taxRate) {
        return new InvoiceLineItem(description, quantity, unitPrice, null, taxRate, null, null);
    }
}
