package com.hyrrapp.modules.billing.invoice.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceFinancialSnapshotDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceLineSnapshotDto;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.InvoiceLineEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class InvoiceSnapshotService {

    private final ObjectMapper objectMapper;

    public InvoiceSnapshotService() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        this.objectMapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
    }

    /**
     * Builds the complete immutable financial snapshot DTO from the entity and lines.
     */
    public InvoiceFinancialSnapshotDto createSnapshot(InvoiceEntity invoice, List<InvoiceLineEntity> lines) {
        List<InvoiceLineSnapshotDto> lineSnapshots = new ArrayList<>();
        if (lines != null) {
            for (InvoiceLineEntity line : lines) {
                lineSnapshots.add(InvoiceLineSnapshotDto.builder()
                        .lineNumber(line.getLineNumber())
                        .lineType(line.getLineType())
                        .productCode(line.getProductCode())
                        .productName(line.getProductName())
                        .planVersionId(line.getPlanVersionId())
                        .description(line.getDescription())
                        .quantity(line.getQuantity())
                        .unitPrice(line.getUnitPrice())
                        .currency(line.getCurrency())
                        .grossAmount(line.getGrossAmount())
                        .discountAmount(line.getDiscountAmount())
                        .taxableAmount(line.getTaxableAmount())
                        .taxRate(line.getTaxRate())
                        .taxAmount(line.getTaxAmount())
                        .netTotal(line.getNetTotal())
                        .periodStart(line.getPeriodStart())
                        .periodEnd(line.getPeriodEnd())
                        .discountDescription(line.getDiscountDescription())
                        .taxDescription(line.getTaxDescription())
                        .metadataJson(line.getMetadataJson())
                        .build());
            }
        }

        return InvoiceFinancialSnapshotDto.builder()
                .invoiceId(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .issuedAt(invoice.getInvoiceDate())
                .periodStart(invoice.getPeriodStart())
                .periodEnd(invoice.getPeriodEnd())
                .dueDate(invoice.getDueDate())
                .currency(invoice.getCurrency())
                .status(invoice.getStatus() != null ? invoice.getStatus().name() : null)
                .paymentTerms(invoice.getPaymentTerms())
                .sellerLegalName(invoice.getSellerLegalName())
                .sellerTradeName(invoice.getSellerTradeName())
                .sellerAddress(invoice.getSellerAddress())
                .sellerTaxId(invoice.getSellerTaxId())
                .sellerEmail(invoice.getSellerEmail())
                .sellerPhone(invoice.getSellerPhone())
                .sellerJurisdiction(invoice.getSellerJurisdiction())
                .billingAccountId(invoice.getBillingAccountId())
                .companyId(invoice.getCompanyId())
                .userId(invoice.getUserId())
                .customerLegalName(invoice.getCustomerName())
                .customerEmail(invoice.getCustomerEmail())
                .customerBillingAddress(invoice.getBillingAddress())
                .customerTaxId(invoice.getCustomerTaxId())
                .customerTaxStatus(invoice.getCustomerTaxStatus())
                .lineItems(lineSnapshots)
                .subtotal(invoice.getSubtotal())
                .discountAmount(invoice.getDiscountAmount())
                .taxableSubtotal(invoice.getTaxableSubtotal())
                .taxRate(invoice.getTaxRate())
                .taxLabel(invoice.getTaxLabel())
                .taxAmount(invoice.getTaxAmount())
                .additionalCharges(invoice.getAdditionalCharges())
                .creditsApplied(invoice.getCreditsApplied())
                .totalAmount(invoice.getTotalAmount())
                .amountPaid(invoice.getAmountPaid())
                .amountRefunded(invoice.getAmountRefunded())
                .amountDue(invoice.getAmountDue())
                .billingEventType(invoice.getBillingEventType())
                .businessEventId(invoice.getBusinessEventId())
                .idempotencyKey(invoice.getIdempotencyKey())
                .finalizedAt(LocalDateTime.now())
                .build();
    }

    /**
     * Serializes snapshot DTO into immutable JSON string.
     */
    public String serializeSnapshot(InvoiceFinancialSnapshotDto snapshot) {
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            log.error("Failed to serialize invoice financial snapshot", e);
            throw new IllegalStateException("Snapshot serialization failed: " + e.getMessage(), e);
        }
    }

    /**
     * Deserializes JSON string back into Snapshot DTO.
     */
    public InvoiceFinancialSnapshotDto deserializeSnapshot(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, InvoiceFinancialSnapshotDto.class);
        } catch (Exception e) {
            log.warn("Failed to deserialize invoice snapshot json: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Computes SHA-256 hash of bytes or string.
     */
    public String computeSha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data);
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            log.error("Failed to calculate SHA-256 hash", e);
            return null;
        }
    }

    public String computeSha256(String text) {
        if (text == null) return null;
        return computeSha256(text.getBytes(StandardCharsets.UTF_8));
    }
}
