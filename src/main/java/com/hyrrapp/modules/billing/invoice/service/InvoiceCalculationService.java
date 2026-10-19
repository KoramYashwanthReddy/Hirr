package com.hyrrapp.modules.billing.invoice.service;

import com.hyrrapp.modules.billing.dto.invoice.InvoiceGenerationRequestDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceLineRequestDto;
import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.InvoiceLineEntity;
import com.hyrrapp.modules.billing.entity.InvoiceStatus;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
public class InvoiceCalculationService {

    private final BillingSettingRepository settingRepository;
    private final com.hyrrapp.modules.billing.tax.service.TaxCalculationService taxCalculationService;

    @org.springframework.beans.factory.annotation.Autowired
    public InvoiceCalculationService(
            BillingSettingRepository settingRepository,
            @org.springframework.beans.factory.annotation.Autowired(required = false)
            com.hyrrapp.modules.billing.tax.service.TaxCalculationService taxCalculationService
    ) {
        this.settingRepository = settingRepository;
        this.taxCalculationService = taxCalculationService;
    }

    public InvoiceCalculationService(BillingSettingRepository settingRepository) {
        this(settingRepository, null);
    }

    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    public static final BigDecimal HUNDRED = new BigDecimal("100.00");

    public record CalculationResult(
            InvoiceEntity invoice,
            List<InvoiceLineEntity> lines
    ) {}

    public CalculationResult calculateAndBuildInvoice(InvoiceGenerationRequestDto request, String invoiceNumber) {
        log.info("Calculating invoice totals for business event {} / type {}",
                request.getBusinessEventId(), request.getBillingEventType());

        // 1. Read default tax settings as fallback
        BigDecimal defaultTaxRate = getTaxRateSetting();
        String taxLabel = getTaxLabelSetting();

        // 2. Read seller settings
        String sellerLegalName = getSetting("seller_legal_name", "HirrApp Technologies Private Limited");
        String sellerTradeName = getSetting("seller_trade_name", "HirrApp");
        String sellerAddress = getSetting("seller_address", "Level 14, Prestige Cyber Towers, Financial District, Hyderabad, Telangana 500032, India");
        String sellerTaxId = getSetting("seller_tax_id", "36AAACH1234F1Z8");
        String sellerEmail = getSetting("seller_email", "billing@hyrrapp.com");
        String sellerPhone = getSetting("seller_phone", "+91 40 6828 0000");
        String sellerJurisdiction = getSetting("seller_jurisdiction", "IN-TG");

        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank())
                ? request.getCurrency().toUpperCase() : getSetting("default_currency", "INR");

        List<InvoiceLineEntity> lineEntities = new ArrayList<>();
        BigDecimal subtotal = ZERO;
        BigDecimal totalLineDiscounts = ZERO;
        BigDecimal totalTaxAmount = ZERO;

        int lineNum = 1;
        if (request.getLines() != null && !request.getLines().isEmpty()) {
            for (InvoiceLineRequestDto reqLine : request.getLines()) {
                int qty = (reqLine.getQuantity() != null && reqLine.getQuantity() > 0) ? reqLine.getQuantity() : 1;
                BigDecimal unitPrice = reqLine.getUnitPrice() != null ? reqLine.getUnitPrice().setScale(2, RoundingMode.HALF_UP) : ZERO;
                BigDecimal gross = unitPrice.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);

                BigDecimal lineDiscount = reqLine.getDiscountAmount() != null ? reqLine.getDiscountAmount().setScale(2, RoundingMode.HALF_UP) : ZERO;
                if (lineDiscount.compareTo(gross) > 0) {
                    lineDiscount = gross;
                }

                BigDecimal taxable = gross.subtract(lineDiscount).setScale(2, RoundingMode.HALF_UP);
                BigDecimal lineTaxRate = reqLine.getTaxRate() != null ? reqLine.getTaxRate().setScale(2, RoundingMode.HALF_UP) : defaultTaxRate;

                BigDecimal lineTax = taxable.multiply(lineTaxRate)
                        .divide(HUNDRED, 2, RoundingMode.HALF_UP);
                BigDecimal netTotal = taxable.add(lineTax).setScale(2, RoundingMode.HALF_UP);

                InvoiceLineEntity lineEntity = InvoiceLineEntity.builder()
                        .lineNumber(lineNum++)
                        .lineType(reqLine.getLineType() != null ? reqLine.getLineType() : "SUBSCRIPTION")
                        .productCode(reqLine.getProductCode())
                        .productName(reqLine.getProductName() != null ? reqLine.getProductName() : "Subscription Plan")
                        .planVersionId(reqLine.getPlanVersionId())
                        .description(reqLine.getDescription() != null ? reqLine.getDescription() : "Standard Subscription")
                        .quantity(qty)
                        .unitPrice(unitPrice)
                        .currency(currency)
                        .grossAmount(gross)
                        .discountAmount(lineDiscount)
                        .taxableAmount(taxable)
                        .taxRate(lineTaxRate)
                        .taxAmount(lineTax)
                        .netTotal(netTotal)
                        .periodStart(reqLine.getPeriodStart() != null ? reqLine.getPeriodStart() : request.getPeriodStart())
                        .periodEnd(reqLine.getPeriodEnd() != null ? reqLine.getPeriodEnd() : request.getPeriodEnd())
                        .metadataJson(reqLine.getMetadataJson())
                        .build();

                lineEntities.add(lineEntity);
                subtotal = subtotal.add(gross);
                totalLineDiscounts = totalLineDiscounts.add(lineDiscount);
                totalTaxAmount = totalTaxAmount.add(lineTax);
            }
        } else {
            // Default single line if none provided
            BigDecimal unitPrice = ZERO;
            BigDecimal gross = ZERO;
            InvoiceLineEntity defaultLine = InvoiceLineEntity.builder()
                    .lineNumber(1)
                    .lineType("SUBSCRIPTION")
                    .productName("Standard Subscription Plan")
                    .description("Subscription Billing Event: " + (request.getBillingEventType() != null ? request.getBillingEventType() : "STANDARD"))
                    .quantity(1)
                    .unitPrice(unitPrice)
                    .currency(currency)
                    .grossAmount(gross)
                    .discountAmount(ZERO)
                    .taxableAmount(gross)
                    .taxRate(defaultTaxRate)
                    .taxAmount(ZERO)
                    .netTotal(ZERO)
                    .periodStart(request.getPeriodStart())
                    .periodEnd(request.getPeriodEnd())
                    .build();
            lineEntities.add(defaultLine);
        }

        // Additional invoice-level discounts and charges
        BigDecimal invoiceLevelDiscount = request.getDiscountAmount() != null
                ? request.getDiscountAmount().setScale(2, RoundingMode.HALF_UP) : ZERO;
        BigDecimal totalDiscount = totalLineDiscounts.add(invoiceLevelDiscount);
        if (totalDiscount.compareTo(subtotal) > 0) {
            totalDiscount = subtotal;
        }

        BigDecimal taxableSubtotal = subtotal.subtract(totalDiscount).setScale(2, RoundingMode.HALF_UP);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime issueDate = now;
        LocalDateTime dueDate = request.getDueDate() != null ? request.getDueDate() : now.plusDays(15);
        LocalDateTime periodStart = request.getPeriodStart() != null ? request.getPeriodStart() : now;
        LocalDateTime periodEnd = request.getPeriodEnd() != null ? request.getPeriodEnd() : now.plusMonths(1);

        // Resolve authoritative tax via TaxCalculationService
        BigDecimal calculatedTaxRate = defaultTaxRate;
        String resolvedTaxLabel = taxLabel;
        if (taxCalculationService != null) {
            try {
                var taxReq = com.hyrrapp.modules.billing.dto.tax.TaxCalculationRequestDto.builder()
                        .billingAccountId(request.getBillingAccountId())
                        .currency(currency)
                        .grossAmount(subtotal)
                        .discountAmount(totalDiscount)
                        .contextType("INVOICE_FINALIZATION")
                        .contextReferenceId(invoiceNumber)
                        .transactionDate(issueDate)
                        .build();
                var taxResult = taxCalculationService.calculateTax(taxReq);
                if (taxResult != null) {
                    calculatedTaxRate = taxResult.getEffectiveTaxRate();
                    totalTaxAmount = taxResult.getTotalTaxAmount();
                    if (Boolean.TRUE.equals(taxResult.getIsReverseCharge())) {
                        resolvedTaxLabel = "Reverse Charge (" + taxResult.getJurisdictionCode() + " 0%)";
                    } else if (Boolean.TRUE.equals(taxResult.getIsExempt())) {
                        resolvedTaxLabel = "Exempt (0%)";
                    } else {
                        resolvedTaxLabel = taxResult.getJurisdictionName() != null
                                ? taxResult.getJurisdictionName() + " (" + calculatedTaxRate + "%)"
                                : "GST (" + calculatedTaxRate + "%)";
                    }
                }
            } catch (Exception ex) {
                log.warn("TaxCalculationService deferred/fallback to default setting: {}", ex.getMessage());
                if (totalTaxAmount.compareTo(ZERO) == 0 && taxableSubtotal.compareTo(ZERO) > 0) {
                    totalTaxAmount = taxableSubtotal.multiply(defaultTaxRate).divide(HUNDRED, 2, RoundingMode.HALF_UP);
                }
            }
        } else if (totalTaxAmount.compareTo(ZERO) == 0 && taxableSubtotal.compareTo(ZERO) > 0) {
            totalTaxAmount = taxableSubtotal.multiply(defaultTaxRate).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        }

        BigDecimal additionalCharges = request.getAdditionalCharges() != null
                ? request.getAdditionalCharges().setScale(2, RoundingMode.HALF_UP) : ZERO;
        BigDecimal creditsApplied = request.getCreditsApplied() != null
                ? request.getCreditsApplied().setScale(2, RoundingMode.HALF_UP) : ZERO;

        BigDecimal totalAmount = taxableSubtotal.add(totalTaxAmount).add(additionalCharges).subtract(creditsApplied);
        if (totalAmount.compareTo(ZERO) < 0) {
            totalAmount = ZERO;
        }
        totalAmount = totalAmount.setScale(2, RoundingMode.HALF_UP);

        InvoiceEntity invoice = InvoiceEntity.builder()
                .invoiceNumber(invoiceNumber)
                .billingAccountId(request.getBillingAccountId())
                .companyId(request.getCompanyId())
                .userId(request.getUserId())
                .transactionId(request.getTransactionId())
                .subscriptionId(request.getSubscriptionId())
                .billingEventType(request.getBillingEventType() != null ? request.getBillingEventType() : "MANUAL")
                .businessEventId(request.getBusinessEventId())
                .idempotencyKey(request.getIdempotencyKey())
                .status(InvoiceStatus.FINALIZED)
                .paymentStatus("PENDING")
                .invoiceDate(issueDate)
                .dueDate(dueDate)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .paymentTerms(request.getPaymentTerms() != null ? request.getPaymentTerms() : "NET 15")
                .currency(currency)
                .subtotal(subtotal)
                .discountAmount(totalDiscount)
                .taxableSubtotal(taxableSubtotal)
                .taxRate(calculatedTaxRate)
                .taxLabel(resolvedTaxLabel)
                .taxAmount(totalTaxAmount)
                .additionalCharges(additionalCharges)
                .creditsApplied(creditsApplied)
                .totalAmount(totalAmount)
                .amountPaid(ZERO)
                .amountRefunded(ZERO)
                .amountDue(totalAmount)
                .customerName(request.getCustomerName() != null ? request.getCustomerName() : "Valued Customer")
                .customerEmail(request.getCustomerEmail() != null ? request.getCustomerEmail() : "billing@hyrrapp.com")
                .billingAddress(request.getBillingAddress() != null ? request.getBillingAddress() : "Standard Customer Billing Address")
                .customerTaxId(request.getCustomerTaxId())
                .customerTaxStatus(request.getCustomerTaxStatus() != null ? request.getCustomerTaxStatus() : "TAXABLE")
                .sellerLegalName(sellerLegalName)
                .sellerTradeName(sellerTradeName)
                .sellerAddress(sellerAddress)
                .sellerTaxId(sellerTaxId)
                .sellerEmail(sellerEmail)
                .sellerPhone(sellerPhone)
                .sellerJurisdiction(sellerJurisdiction)
                .pdfUrl("/api/v1/billing/customer/invoices/" + invoiceNumber + "/download")
                .version(0L)
                .build();

        return new CalculationResult(invoice, lineEntities);
    }

    public BigDecimal getTaxRateSetting() {
        return settingRepository.findBySettingKey("tax_rate")
                .map(s -> {
                    try {
                        return new BigDecimal(s.getSettingValue()).setScale(2, RoundingMode.HALF_UP);
                    } catch (Exception ex) {
                        return new BigDecimal("18.00");
                    }
                })
                .orElse(new BigDecimal("18.00"));
    }

    public String getTaxLabelSetting() {
        return settingRepository.findBySettingKey("tax_label")
                .map(BillingSettingEntity::getSettingValue)
                .orElse("GST (18%)");
    }

    private String getSetting(String key, String fallback) {
        return settingRepository.findBySettingKey(key)
                .map(BillingSettingEntity::getSettingValue)
                .filter(s -> !s.isBlank())
                .orElse(fallback);
    }
}
