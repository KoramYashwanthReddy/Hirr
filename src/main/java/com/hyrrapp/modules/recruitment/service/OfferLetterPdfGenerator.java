package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.modules.recruitment.entity.JobOffer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class OfferLetterPdfGenerator {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MMMM dd, yyyy");
    private static final int MAX_LINES_PER_PAGE = 45;

    public byte[] generateOfferPdf(
            JobOffer offer,
            String candidateName,
            String candidateEmail,
            String jobTitle,
            String companyName) {

        if (offer == null) {
            throw new IllegalArgumentException("JobOffer cannot be null");
        }

        try {
            List<String> textLines = buildOfferLetterLines(offer, candidateName, candidateEmail, jobTitle, companyName);
            List<List<String>> pages = chunkIntoPages(textLines);
            int totalPages = Math.max(1, pages.size());

            StringBuilder pdf = new StringBuilder();
            pdf.append("%PDF-1.4\n");

            List<Integer> objectOffsets = new ArrayList<>();
            objectOffsets.add(0); // 0 is dummy

            // 1 0 obj (Catalog)
            objectOffsets.add(pdf.length());
            pdf.append("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

            // 2 0 obj (Pages)
            int fontObjId = 3 + totalPages * 2;
            List<Integer> pageObjIds = new ArrayList<>();
            for (int i = 0; i < totalPages; i++) {
                pageObjIds.add(3 + i * 2);
            }

            objectOffsets.add(pdf.length());
            pdf.append("2 0 obj\n<< /Type /Pages /Kids [");
            for (int pId : pageObjIds) {
                pdf.append(pId).append(" 0 R ");
            }
            pdf.append("] /Count ").append(totalPages).append(" >>\nendobj\n");

            // Pages and Streams
            for (int i = 0; i < totalPages; i++) {
                int streamObjId = 4 + i * 2;
                List<String> pageLines = pages.get(i);

                StringBuilder streamContent = new StringBuilder();
                streamContent.append("BT\n");
                streamContent.append("/F1 9.0 Tf\n");
                streamContent.append("14 TL\n");
                streamContent.append("40 750 Td\n");

                // Page Header
                String header = String.format("%s | FORMAL OFFER OF EMPLOYMENT -- Page %d of %d",
                        sanitizePdfText(companyName != null ? companyName.toUpperCase() : "HIRRAPP"), i + 1, totalPages);
                streamContent.append("(").append(padCenter(header, 90)).append(") '\n");
                streamContent.append("() '\n");

                for (String line : pageLines) {
                    if (line == null) {
                        streamContent.append("() '\n");
                        continue;
                    }
                    String clean = sanitizePdfText(line);
                    if (clean.length() > 105) {
                        clean = clean.substring(0, 102) + "...";
                    }
                    streamContent.append("(").append(clean).append(") '\n");
                }

                // Fill page
                int rendered = pageLines.size() + 2;
                for (int pad = rendered; pad < MAX_LINES_PER_PAGE; pad++) {
                    streamContent.append("() '\n");
                }

                // Page Footer
                String footer = String.format("Confidential Employment Offer | Offer ID: #%d (v%d) | %s",
                        offer.getId() != null ? offer.getId() : 0,
                        offer.getVersion() != null ? offer.getVersion() : 1,
                        offer.getCreatedAt() != null ? offer.getCreatedAt().format(DATE_FMT) : "");
                streamContent.append("(").append(padCenter(footer, 90)).append(") '\n");
                streamContent.append("ET\n");

                byte[] streamBytes = streamContent.toString().getBytes(StandardCharsets.ISO_8859_1);

                // Page Object
                objectOffsets.add(pdf.length());
                pdf.append(3 + i * 2).append(" 0 obj\n");
                pdf.append("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] ");
                pdf.append("/Contents ").append(streamObjId).append(" 0 R ");
                pdf.append("/Resources << /Font << /F1 ").append(fontObjId).append(" 0 R >> >> >>\n");
                pdf.append("endobj\n");

                // Stream Object
                objectOffsets.add(pdf.length());
                pdf.append(streamObjId).append(" 0 obj\n");
                pdf.append("<< /Length ").append(streamBytes.length).append(" >>\nstream\n");
                pdf.append(streamContent);
                pdf.append("endstream\nendobj\n");
            }

            // Font Object
            objectOffsets.add(pdf.length());
            pdf.append(fontObjId).append(" 0 obj\n");
            pdf.append("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n");

            // Cross-Reference Table
            int xrefOffset = pdf.length();
            int totalObjects = fontObjId + 1;
            pdf.append("xref\n0 ").append(totalObjects).append("\n");
            pdf.append("0000000000 65535 f \n");
            for (int k = 1; k < totalObjects; k++) {
                pdf.append(String.format("%010d 00000 n \n", objectOffsets.get(k)));
            }

            // Trailer
            pdf.append("trailer\n<< /Size ").append(totalObjects).append(" /Root 1 0 R >>\n");
            pdf.append("startxref\n").append(xrefOffset).append("\n%%EOF\n");

            return pdf.toString().getBytes(StandardCharsets.ISO_8859_1);
        } catch (Exception e) {
            log.error("Failed to generate offer letter PDF for offer ID {}: {}", offer.getId(), e.getMessage(), e);
            throw new RuntimeException("Offer letter PDF generation failed: " + e.getMessage(), e);
        }
    }

    private List<String> buildOfferLetterLines(JobOffer offer, String candidateName, String candidateEmail, String jobTitle, String companyName) {
        List<String> lines = new ArrayList<>();

        lines.add("==========================================================================================");
        lines.add(padCenter("FORMAL EMPLOYMENT OFFER LETTER", 90));
        lines.add("==========================================================================================");
        lines.add("");
        lines.add("Date: " + (offer.getCreatedAt() != null ? offer.getCreatedAt().format(DATE_FMT) : ""));
        lines.add("To:   " + (candidateName != null ? candidateName : "Valued Candidate"));
        if (candidateEmail != null) {
            lines.add("Email: " + candidateEmail);
        }
        lines.add("From: " + (companyName != null ? companyName : "HirrApp Partner Employer"));
        lines.add("");
        lines.add("Dear " + (candidateName != null ? candidateName : "Candidate") + ",");
        lines.add("");
        lines.add("We are thrilled to extend this formal offer of employment to join our organization.");
        lines.add("Based on your outstanding interview evaluations and qualifications, we believe your skills");
        lines.add("and leadership will make a significant impact on our team.");
        lines.add("");
        lines.add("--- POSITION & EMPLOYMENT DETAILS ---");
        lines.add("Position Title:        " + (jobTitle != null ? jobTitle : "Software Engineering Specialist"));
        lines.add("Employment Type:       " + (offer.getEmploymentType() != null ? offer.getEmploymentType() : "FULL_TIME"));
        if (offer.getProposedStartDate() != null) {
            lines.add("Proposed Start Date:   " + offer.getProposedStartDate().format(DATE_FMT));
        }
        lines.add("");
        lines.add("--- COMPENSATION & REWARDS STRUCTURE ---");
        String curr = offer.getCurrency() != null ? offer.getCurrency() : "USD";
        String period = offer.getPayPeriod() != null ? offer.getPayPeriod() : "ANNUAL";
        lines.add(String.format("Base Salary:           %s %,.2f (%s)", curr, offer.getBaseSalary().doubleValue(), period));

        if (offer.getSignOnBonus() != null && offer.getSignOnBonus().compareTo(BigDecimal.ZERO) > 0) {
            lines.add(String.format("Sign-on Bonus:         %s %,.2f", curr, offer.getSignOnBonus().doubleValue()));
        }
        if (offer.getVariableCompensation() != null && offer.getVariableCompensation().compareTo(BigDecimal.ZERO) > 0) {
            lines.add(String.format("Variable / Incentive:  %s %,.2f", curr, offer.getVariableCompensation().doubleValue()));
        }
        if (offer.getEquityGrantDetails() != null && !offer.getEquityGrantDetails().isBlank()) {
            lines.add("Equity Compensation:   " + offer.getEquityGrantDetails());
        }
        if (offer.getBenefitsSummary() != null && !offer.getBenefitsSummary().isBlank()) {
            lines.add("Benefits Summary:      " + offer.getBenefitsSummary());
        }
        lines.add("");
        if (offer.getSpecialConditions() != null && !offer.getSpecialConditions().isBlank()) {
            lines.add("--- SPECIAL TERMS & CONTINGENCIES ---");
            lines.add(offer.getSpecialConditions());
            lines.add("");
        }

        lines.add("--- ACCEPTANCE & VALIDITY DEADLINE ---");
        if (offer.getExpirationDate() != null) {
            lines.add("This offer of employment is valid until: " + offer.getExpirationDate().format(DATE_FMT));
            lines.add("Please review, sign, and return this agreement prior to the stated deadline.");
        } else {
            lines.add("Please respond to confirm your acceptance within 7 calendar days of receipt.");
        }
        lines.add("");
        lines.add("Sincerely,");
        lines.add(companyName != null ? companyName : "HirrApp Recruitment Team");
        lines.add("");
        lines.add("------------------------------------------------------------------------------------------");
        lines.add("CANDIDATE ACCEPTANCE:");
        lines.add("I accept this offer of employment and agree to the terms outlined herein.");
        lines.add("");
        lines.add("Signature: ____________________________________   Date: __________________________________");

        return lines;
    }

    private List<List<String>> chunkIntoPages(List<String> allLines) {
        List<List<String>> pages = new ArrayList<>();
        List<String> currentPage = new ArrayList<>();

        for (String line : allLines) {
            currentPage.add(line);
            if (currentPage.size() >= MAX_LINES_PER_PAGE - 4) {
                pages.add(currentPage);
                currentPage = new ArrayList<>();
            }
        }
        if (!currentPage.isEmpty()) {
            pages.add(currentPage);
        }
        return pages;
    }

    private String sanitizePdfText(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)")
                .replaceAll("[\\r\\n]", " ");
    }

    private String padCenter(String text, int width) {
        if (text == null) text = "";
        if (text.length() >= width) return text;
        int pad = (width - text.length()) / 2;
        return " ".repeat(pad) + text;
    }
}

