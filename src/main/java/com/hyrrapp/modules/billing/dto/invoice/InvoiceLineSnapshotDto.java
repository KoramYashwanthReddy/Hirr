package com.hyrrapp.modules.billing.dto.invoice;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceLineSnapshotDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer lineNumber;
    private String lineType;
    private String productCode;
    private String productName;
    private Long planVersionId;
    private String description;
    private Integer quantity;
    private BigDecimal unitPrice;
    private String currency;
    private BigDecimal grossAmount;
    private BigDecimal discountAmount;
    private BigDecimal taxableAmount;
    private BigDecimal taxRate;
    private BigDecimal taxAmount;
    private BigDecimal netTotal;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private String discountDescription;
    private String taxDescription;
    private String metadataJson;
}
