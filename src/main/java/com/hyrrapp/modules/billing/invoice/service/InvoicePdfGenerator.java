package com.hyrrapp.modules.billing.invoice.service;

import com.hyrrapp.modules.billing.dto.invoice.InvoiceFinancialSnapshotDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceLineSnapshotDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class InvoicePdfGenerator {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final int MAX_LINES_PER_PAGE = 46;

    /**
     * Generates a professional, multi-page capable PDF-1.4 document strictly from the immutable financial snapshot.
     */
    public byte[] generatePdf(InvoiceFinancialSnapshotDto snapshot) {
        if (snapshot == null) {
            throw new IllegalArgumentException("Cannot generate PDF from null invoice snapshot");
        }

        try {
            List<String> allLines = buildPdfDocumentLines(snapshot);

            // Chunk lines into pages
            List<List<String>> pages = chunkIntoPages(allLines);
            int totalPages = Math.max(1, pages.size());

            // Build PDF objects
            // 1: Catalog
            // 2: Pages container
            // For page i (0-based):
            //   Page object id: 3 + i * 2
            //   Content stream id: 4 + i * 2
            // Font object id: 3 + totalPages * 2

            int fontObjId = 3 + totalPages * 2;
            List<Integer> pageObjIds = new ArrayList<>();
            for (int i = 0; i < totalPages; i++) {
                pageObjIds.add(3 + i * 2);
            }

            StringBuilder pdf = new StringBuilder();
            pdf.append("%PDF-1.4\n");

            List<Integer> objectOffsets = new ArrayList<>();
            // object 0 dummy offset
            objectOffsets.add(0);

            // 1 0 obj (Catalog)
            objectOffsets.add(pdf.length());
            pdf.append("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

            // 2 0 obj (Pages)
            objectOffsets.add(pdf.length());
            pdf.append("2 0 obj\n<< /Type /Pages /Kids [");
            for (int pId : pageObjIds) {
                pdf.append(pId).append(" 0 R ");
            }
            pdf.append("] /Count ").append(totalPages).append(" >>\nendobj\n");

            // Write each page and its stream
            for (int i = 0; i < totalPages; i++) {
                int pageObjId = 3 + i * 2;
                int streamObjId = 4 + i * 2;
                List<String> pageLines = pages.get(i);

                // Build page stream content
                StringBuilder streamContent = new StringBuilder();
                streamContent.append("BT\n");
                streamContent.append("/F1 8.5 Tf\n");
                streamContent.append("13 TL\n");
                streamContent.append("30 755 Td\n");

                // Page Running Header
                String pageHeader = String.format("HIRR PLATFORM | TAX INVOICE  --  [ Page %d of %d ]  --  INV: %s",
                        i + 1, totalPages, sanitizePdfText(snapshot.getInvoiceNumber()));
                streamContent.append("(").append(padCenter(pageHeader, 98)).append(") '\n");
                streamContent.append("() '\n");

                for (String line : pageLines) {
                    if (line == null) {
                        streamContent.append("() '\n");
                        continue;
                    }
                    String clean = sanitizePdfText(line);
                    if (clean.length() > 115) {
                        clean = clean.substring(0, 112) + "...";
                    }
                    streamContent.append("(").append(clean).append(") '\n");
                }

                // Fill remaining lines to push footer to bottom
                int renderedLines = pageLines.size() + 2;
                for (int pad = renderedLines; pad < MAX_LINES_PER_PAGE; pad++) {
                    streamContent.append("() '\n");
                }

                // Page Running Footer
                String footerHash = snapshot.getDocumentHash() != null
                        ? snapshot.getDocumentHash().substring(0, Math.min(24, snapshot.getDocumentHash().length())) + "..."
                        : "AUTHENTICATED-LEDGER";
                String pageFooter = String.format("Confidential | Page %d of %d | Integrity Hash: %s",
                        i + 1, totalPages, footerHash);
                streamContent.append("(").append(padCenter(pageFooter, 98)).append(") '\n");

                streamContent.append("ET\n");

                byte[] streamBytes = streamContent.toString().getBytes(StandardCharsets.ISO_8859_1);

                // Page Object
                objectOffsets.add(pdf.length());
                pdf.append(pageObjId).append(" 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents ")
                        .append(streamObjId).append(" 0 R /Resources << /Font << /F1 ").append(fontObjId)
                        .append(" 0 R >> >> >>\nendobj\n");

                // Stream Object
                objectOffsets.add(pdf.length());
                pdf.append(streamObjId).append(" 0 obj\n<< /Length ").append(streamBytes.length).append(" >>\nstream\n");
                pdf.append(streamContent);
                pdf.append("endstream\nendobj\n");
            }

            // Font Object
            objectOffsets.add(pdf.length());
            pdf.append(fontObjId).append(" 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>\nendobj\n");

            // Xref Table
            int totalObjects = fontObjId + 1;
            int startXref = pdf.length();
            pdf.append("xref\n0 ").append(totalObjects).append("\n0000000000 65535 f \n");
            for (int i = 1; i < totalObjects; i++) {
                pdf.append(String.format("%010d 00000 n \n", objectOffsets.get(i)));
            }

            pdf.append("trailer\n<< /Size ").append(totalObjects).append(" /Root 1 0 R >>\nstartxref\n")
                    .append(startXref).append("\n%%EOF\n");

            return pdf.toString().getBytes(StandardCharsets.ISO_8859_1);
        } catch (Exception e) {
            log.error("Failed to render PDF for invoice {}", snapshot.getInvoiceNumber(), e);
            throw new RuntimeException("PDF generation failed: " + e.getMessage(), e);
        }
    }

    private List<List<String>> chunkIntoPages(List<String> allLines) {
        List<List<String>> pages = new ArrayList<>();
        List<String> current = new ArrayList<>();
        int capacity = MAX_LINES_PER_PAGE - 5; // allow margin for page headers & footers

        for (String line : allLines) {
            current.add(line);
            if (current.size() >= capacity) {
                pages.add(new ArrayList<>(current));
                current.clear();
            }
        }
        if (!current.isEmpty() || pages.isEmpty()) {
            pages.add(current);
        }
        return pages;
    }

    private List<String> buildPdfDocumentLines(InvoiceFinancialSnapshotDto s) {
        List<String> lines = new ArrayList<>();

        String sep = "==================================================================================================";
        String thinSep = "--------------------------------------------------------------------------------------------------";

        lines.add(sep);
        lines.add(padCenter("HIRR PLATFORM | OFFICIAL TAX INVOICE", 98));
        lines.add(sep);
        lines.add(null);

        // Metadata Header
        String invNo = s.getInvoiceNumber() != null ? s.getInvoiceNumber() : "N/A";
        String issueDate = s.getIssuedAt() != null ? s.getIssuedAt().format(DATE_FMT) : "N/A";
        String status = s.getStatus() != null ? s.getStatus() : "FINALIZED";
        String currency = normalizeCurrency(s.getCurrency());

        lines.add(String.format("INVOICE NO: %-35s  DATE OF ISSUE: %-25s  STATUS: %s", invNo, issueDate, status));

        String pStart = s.getPeriodStart() != null ? s.getPeriodStart().format(DAY_FMT) : "N/A";
        String pEnd = s.getPeriodEnd() != null ? s.getPeriodEnd().format(DAY_FMT) : "N/A";
        String dueDate = s.getDueDate() != null ? s.getDueDate().format(DAY_FMT) : "N/A";
        lines.add(String.format("BILLING PERIOD: %s to %-21s  PAYMENT DUE:   %-25s  CURRENCY: %s", pStart, pEnd, dueDate, currency));
        lines.add(thinSep);

        // Seller and Customer Section
        lines.add(String.format("%-50s  %-46s", "ISSUED BY (SELLER):", "BILLED TO (CUSTOMER):"));
        lines.add(String.format("%-50s  %-46s",
                truncate(s.getSellerLegalName() != null ? s.getSellerLegalName() : "HirrApp Technologies Pvt Ltd", 48),
                truncate(s.getCustomerLegalName() != null ? s.getCustomerLegalName() : "Customer", 44)));

        lines.add(String.format("Tax ID / GSTIN: %-34s  Tax ID / GSTIN: %-30s",
                truncate(s.getSellerTaxId() != null ? s.getSellerTaxId() : "N/A", 32),
                truncate(s.getCustomerTaxId() != null ? s.getCustomerTaxId() : "N/A", 28)));

        lines.add(String.format("Email: %-43s  Email: %-39s",
                truncate(s.getSellerEmail() != null ? s.getSellerEmail() : "billing@hyrrapp.com", 41),
                truncate(s.getCustomerEmail() != null ? s.getCustomerEmail() : "N/A", 37)));

        lines.add(String.format("Address: %-41s  Address: %-37s",
                truncate(s.getSellerAddress() != null ? s.getSellerAddress() : "Financial District, Hyderabad, India", 39),
                truncate(s.getCustomerBillingAddress() != null ? s.getCustomerBillingAddress() : "Standard Billing Address", 35)));

        lines.add(thinSep);
        lines.add(null);

        // Line Items Table Header
        lines.add(String.format("%-4s  %-42s  %-5s  %-12s  %-12s  %-12s",
                "#", "DESCRIPTION", "QTY", "UNIT PRICE", "TAXABLE", "TOTAL"));
        lines.add(thinSep);

        // Line Items
        if (s.getLineItems() != null && !s.getLineItems().isEmpty()) {
            for (InvoiceLineSnapshotDto item : s.getLineItems()) {
                int num = item.getLineNumber() != null ? item.getLineNumber() : 1;
                String desc = item.getDescription() != null ? item.getDescription() : "Subscription Item";
                int qty = item.getQuantity() != null ? item.getQuantity() : 1;
                BigDecimal unitPrice = item.getUnitPrice() != null ? item.getUnitPrice() : BigDecimal.ZERO;
                BigDecimal taxable = item.getTaxableAmount() != null ? item.getTaxableAmount() : BigDecimal.ZERO;
                BigDecimal net = item.getNetTotal() != null ? item.getNetTotal() : BigDecimal.ZERO;

                lines.add(String.format("%-4d  %-42s  %-5d  %-12s  %-12s  %-12s",
                        num, truncate(desc, 42), qty,
                        formatAmount(unitPrice), formatAmount(taxable), formatAmount(net)));
            }
        } else {
            lines.add(String.format("%-4d  %-42s  %-5d  %-12s  %-12s  %-12s",
                    1, "Subscription Service Plan", 1,
                    formatAmount(s.getSubtotal()), formatAmount(s.getTaxableSubtotal()), formatAmount(s.getTotalAmount())));
        }

        lines.add(thinSep);
        lines.add(null);

        // Financial Summary Block (Right Aligned)
        lines.add(padLeft(String.format("SUBTOTAL:          %s %14s", currency, formatAmount(s.getSubtotal())), 98));
        if (s.getDiscountAmount() != null && s.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            lines.add(padLeft(String.format("DISCOUNTS:       - %s %14s", currency, formatAmount(s.getDiscountAmount())), 98));
        }
        lines.add(padLeft(String.format("TAXABLE SUBTOTAL:  %s %14s", currency, formatAmount(s.getTaxableSubtotal())), 98));

        String taxLbl = s.getTaxLabel() != null ? s.getTaxLabel() : "TAX (18%)";
        lines.add(padLeft(String.format("%-17s  %s %14s", truncate(taxLbl, 17), currency, formatAmount(s.getTaxAmount())), 98));

        if (s.getAdditionalCharges() != null && s.getAdditionalCharges().compareTo(BigDecimal.ZERO) > 0) {
            lines.add(padLeft(String.format("ADDITIONAL CHARGES:%s %14s", currency, formatAmount(s.getAdditionalCharges())), 98));
        }
        if (s.getCreditsApplied() != null && s.getCreditsApplied().compareTo(BigDecimal.ZERO) > 0) {
            lines.add(padLeft(String.format("CREDITS APPLIED: - %s %14s", currency, formatAmount(s.getCreditsApplied())), 98));
        }

        lines.add(padLeft("----------------------------------------", 98));
        lines.add(padLeft(String.format("TOTAL INVOICE:     %s %14s", currency, formatAmount(s.getTotalAmount())), 98));
        lines.add(padLeft(String.format("AMOUNT PAID:       %s %14s", currency, formatAmount(s.getAmountPaid())), 98));

        if (s.getAmountRefunded() != null && s.getAmountRefunded().compareTo(BigDecimal.ZERO) > 0) {
            lines.add(padLeft(String.format("AMOUNT REFUNDED:   %s %14s", currency, formatAmount(s.getAmountRefunded())), 98));
        }

        lines.add(padLeft(String.format("AMOUNT DUE:        %s %14s", currency, formatAmount(s.getAmountDue())), 98));
        lines.add(padLeft("========================================", 98));

        lines.add(null);
        lines.add(thinSep);
        lines.add("PAYMENT TERMS: " + (s.getPaymentTerms() != null ? s.getPaymentTerms() : "NET 15"));
        if (s.getBusinessEventId() != null) {
            lines.add("BUSINESS EVENT REFERENCE: " + s.getBusinessEventId() + " (" + (s.getBillingEventType() != null ? s.getBillingEventType() : "STANDARD") + ")");
        }
        lines.add("LEGAL DECLARATION: This is a computer-generated tax invoice and requires no physical signature.");
        lines.add("TAX JURISDICTION: " + (s.getSellerJurisdiction() != null ? s.getSellerJurisdiction() : "IN-TG"));
        lines.add(sep);

        return lines;
    }

    private String normalizeCurrency(String currency) {
        if (currency == null || currency.isBlank()) return "USD";
        String c = currency.trim().toUpperCase();
        return switch (c) {
            case "₹", "INR" -> "INR";
            case "€", "EUR" -> "EUR";
            case "£", "GBP" -> "GBP";
            case "$", "USD" -> "USD";
            default -> c;
        };
    }

    private String formatAmount(BigDecimal amount) {
        if (amount == null) return "0.00";
        return String.format("%,.2f", amount);
    }

    private String sanitizePdfText(String text) {
        if (text == null) return "";
        // Replace common unicode quotation marks and dashes with ascii equivalents
        String normalized = text.replace('\u2018', '\'')
                .replace('\u2019', '\'')
                .replace('\u201c', '"')
                .replace('\u201d', '"')
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace("₹", "INR ")
                .replace("€", "EUR ")
                .replace("£", "GBP ")
                .replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)")
                .replace("\r", "")
                .replace("\n", " ");

        // Filter to standard ISO-8859-1 characters to avoid binary corruptions in Type1 fonts
        StringBuilder sb = new StringBuilder(normalized.length());
        for (char c : normalized.toCharArray()) {
            if (c >= 32 && c <= 126) {
                sb.append(c);
            } else if (c >= 160 && c <= 255) {
                sb.append(c);
            } else {
                sb.append(' ');
            }
        }
        return sb.toString();
    }

    private String truncate(String text, int max) {
        if (text == null) return "";
        String clean = sanitizePdfText(text);
        return clean.length() > max ? clean.substring(0, max - 3) + "..." : clean;
    }

    private String padLeft(String text, int width) {
        if (text == null) text = "";
        if (text.length() >= width) return text;
        return " ".repeat(width - text.length()) + text;
    }

    private String padCenter(String text, int width) {
        if (text == null) text = "";
        if (text.length() >= width) return text;
        int left = (width - text.length()) / 2;
        int right = width - text.length() - left;
        return " ".repeat(left) + text + " ".repeat(right);
    }
}
