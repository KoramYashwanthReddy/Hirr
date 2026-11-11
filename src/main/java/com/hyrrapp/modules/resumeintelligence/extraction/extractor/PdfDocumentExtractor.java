package com.hyrrapp.modules.resumeintelligence.extraction.extractor;

import com.hyrrapp.modules.resumeintelligence.extraction.config.ResumeExtractionProperties;
import com.hyrrapp.modules.resumeintelligence.extraction.model.*;
import com.hyrrapp.modules.resumeintelligence.extraction.normalizer.TextNormalizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Page-aware, deterministic text extractor for PDF documents using Apache PDFBox 3.0.5.
 * Preserves visual reading order via position sorting, records page boundaries, detects encrypted
 * or corrupted files, and flags image-only scanned PDFs requiring OCR.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PdfDocumentExtractor implements DocumentFormatExtractor {

    private final TextNormalizer textNormalizer;

    @Override
    public boolean supports(String extension, String mimeType) {
        if (extension != null && extension.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            return true;
        }
        return mimeType != null && mimeType.toLowerCase(Locale.ROOT).contains("pdf");
    }

    @Override
    public ExtractionResult extract(Long documentId, Long candidateId, String filename, byte[] bytes, ResumeExtractionProperties properties) {
        long startTime = System.currentTimeMillis();
        List<String> warnings = new ArrayList<>();

        if (bytes == null || bytes.length == 0) {
            return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.INSUFFICIENT_TEXT,
                    "Document is empty (zero bytes)", startTime, warnings, false);
        }

        try (PDDocument document = Loader.loadPDF(bytes)) {
            // 1. Encryption check
            if (document.isEncrypted()) {
                return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.ENCRYPTED,
                        "PDF document is encrypted or password-protected and cannot be read without credentials",
                        startTime, warnings, false);
            }

            int totalPages = document.getNumberOfPages();
            if (totalPages == 0) {
                return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.INSUFFICIENT_TEXT,
                        "PDF contains zero pages", startTime, warnings, false);
            }

            int pagesToProcess = Math.min(totalPages, properties.getMaxPages());
            boolean hasWarning = false;
            if (totalPages > properties.getMaxPages()) {
                warnings.add("Document page count (" + totalPages + ") exceeds maximum limit (" +
                        properties.getMaxPages() + "); extraction truncated to first " + pagesToProcess + " pages.");
                hasWarning = true;
            }

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(properties.isSortByPosition());

            List<PageExtractionData> pageDataList = new ArrayList<>();
            StringBuilder fullRawText = new StringBuilder();
            StringBuilder fullNormalizedText = new StringBuilder();
            boolean multiColumnDetected = false;

            for (int pageNum = 1; pageNum <= pagesToProcess; pageNum++) {
                stripper.setStartPage(pageNum);
                stripper.setEndPage(pageNum);
                String rawPageText = stripper.getText(document);

                // Extract annotations & hyperlinks under text from the page
                org.apache.pdfbox.pdmodel.PDPage page = document.getPage(pageNum - 1);
                List<String> pageLinks = extractPageHyperlinks(page);
                if (!pageLinks.isEmpty()) {
                    StringBuilder linkBlock = new StringBuilder("\n\n--- Extracted Document Hyperlinks & Contacts ---\n");
                    for (String link : pageLinks) {
                        linkBlock.append(link).append("\n");
                    }
                    rawPageText = rawPageText + linkBlock.toString();
                }

                TextNormalizer.NormalizationResult normPage = textNormalizer.normalize(rawPageText);

                pageDataList.add(PageExtractionData.builder()
                        .pageNumber(pageNum)
                        .rawText(rawPageText)
                        .normalizedText(normPage.normalizedText())
                        .characterCount(normPage.characterCount())
                        .lineCount(normPage.lineCount())
                        .build());

                fullRawText.append(rawPageText).append("\n");
                fullNormalizedText.append(normPage.normalizedText()).append("\n\n");

                // Check for multi-column gap indicators (e.g. 4+ contiguous spaces within multiple lines)
                if (!multiColumnDetected && containsColumnGaps(rawPageText)) {
                    multiColumnDetected = true;
                }
            }

            if (multiColumnDetected) {
                warnings.add("Likely multi-column layout detected; position-based reading order preserved.");
            }

            TextNormalizer.NormalizationResult fullNorm = textNormalizer.normalize(fullRawText.toString());
            long duration = System.currentTimeMillis() - startTime;

            // 2. Scanned PDF / Insufficient text detection
            boolean requiresOcr = false;
            ExtractionStatus status = ExtractionStatus.COMPLETED;

            if (fullNorm.characterCount() < properties.getMinExtractableCharacters()) {
                requiresOcr = true;
                status = ExtractionStatus.REQUIRES_OCR;
                warnings.add("Document has insufficient extractable text (" + fullNorm.characterCount() +
                        " chars < threshold " + properties.getMinExtractableCharacters() +
                        "); document appears to be a scanned image or photo PDF requiring OCR processing.");
            } else if (hasWarning) {
                status = ExtractionStatus.COMPLETED_WITH_WARNINGS;
            }

            ExtractionDiagnostics diagnostics = ExtractionDiagnostics.builder()
                    .extractionEngine("Apache PDFBox 3.0.5")
                    .processingDurationMs(duration)
                    .detectedEncoding("UTF-8")
                    .warnings(warnings)
                    .requiresOcr(requiresOcr)
                    .pageCount(totalPages)
                    .lineCount(fullNorm.lineCount())
                    .wordCount(fullNorm.wordCount())
                    .rawCharacterCount(fullRawText.length())
                    .normalizedCharacterCount(fullNorm.characterCount())
                    .build();

            return ExtractionResult.builder()
                    .documentId(documentId)
                    .candidateId(candidateId)
                    .filename(filename)
                    .detectedFormat("PDF")
                    .status(status)
                    .rawText(fullRawText.toString().trim())
                    .normalizedText(fullNorm.normalizedText())
                    .pages(pageDataList)
                    .diagnostics(diagnostics)
                    .extractedAt(Instant.now())
                    .retryEligible(false)
                    .build();

        } catch (org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException ex) {
            log.warn("PDF document [{}] is encrypted or password-protected: {}", filename, ex.getMessage());
            return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.ENCRYPTED,
                    "PDF document is encrypted or password-protected and cannot be read without credentials: " + ex.getMessage(),
                    startTime, warnings, false);
        } catch (IOException ex) {
            if (ex.getMessage() != null && (ex.getMessage().toLowerCase(Locale.ROOT).contains("password")
                    || ex.getMessage().toLowerCase(Locale.ROOT).contains("encrypted")
                    || ex.getMessage().toLowerCase(Locale.ROOT).contains("encryption"))) {
                log.warn("PDF document [{}] is encrypted or password-protected: {}", filename, ex.getMessage());
                return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.ENCRYPTED,
                        "PDF document is encrypted or password-protected and cannot be read without credentials: " + ex.getMessage(),
                        startTime, warnings, false);
            }
            log.error("Failed to extract PDF document [{}]: {}", filename, ex.getMessage());
            return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.CORRUPTED,
                    "Malformed or corrupted PDF document structure: " + ex.getMessage(),
                    startTime, warnings, false);
        } catch (Exception ex) {
            log.error("Unexpected error during PDF extraction [{}]: {}", filename, ex.getMessage(), ex);
            return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.FAILED,
                    "Internal extraction error: " + ex.getMessage(),
                    startTime, warnings, true);
        }
    }

    private boolean containsColumnGaps(String pageText) {
        if (pageText == null) return false;
        int gapLineCount = 0;
        String[] lines = pageText.split("\n");
        for (String line : lines) {
            if (line.contains("    ") && line.trim().length() > 20) {
                gapLineCount++;
                if (gapLineCount >= 3) return true;
            }
        }
        return false;
    }

    private ExtractionResult buildErrorResult(Long documentId, Long candidateId, String filename,
                                              ExtractionStatus status, String reason, long startTime,
                                              List<String> warnings, boolean retryEligible) {
        warnings.add(reason);
        long duration = System.currentTimeMillis() - startTime;
        ExtractionDiagnostics diagnostics = ExtractionDiagnostics.builder()
                .extractionEngine("Apache PDFBox 3.0.5")
                .processingDurationMs(duration)
                .detectedEncoding("UTF-8")
                .warnings(warnings)
                .requiresOcr(status == ExtractionStatus.REQUIRES_OCR)
                .pageCount(0)
                .lineCount(0)
                .wordCount(0)
                .rawCharacterCount(0)
                .normalizedCharacterCount(0)
                .build();

        return ExtractionResult.builder()
                .documentId(documentId)
                .candidateId(candidateId)
                .filename(filename)
                .detectedFormat("PDF")
                .status(status)
                .rawText("")
                .normalizedText("")
                .pages(List.of())
                .diagnostics(diagnostics)
                .extractedAt(Instant.now())
                .failureReason(reason)
                .retryEligible(retryEligible)
                .build();
    }

    private List<String> extractPageHyperlinks(org.apache.pdfbox.pdmodel.PDPage page) {
        List<String> links = new ArrayList<>();
        if (page == null) return links;
        try {
            List<org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation> annotations = page.getAnnotations();
            if (annotations == null) return links;

            for (org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation annotation : annotations) {
                if (annotation instanceof org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink link) {
                    String uri = null;
                    org.apache.pdfbox.pdmodel.interactive.action.PDAction action = link.getAction();
                    if (action instanceof org.apache.pdfbox.pdmodel.interactive.action.PDActionURI actionURI) {
                        uri = actionURI.getURI();
                    } else if (link.getDestination() instanceof org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDNamedDestination namedDest) {
                        String dest = namedDest.getNamedDestination();
                        if (dest != null && (dest.startsWith("http") || dest.startsWith("mailto:") || dest.startsWith("tel:"))) {
                            uri = dest;
                        }
                    }

                    if (uri != null && !uri.isBlank()) {
                        String clean = uri.trim();
                        if (clean.startsWith("mailto:")) {
                            String email = clean.substring(7).split("\\?")[0].trim();
                            if (!email.isBlank()) {
                                links.add("Email: " + email);
                            }
                        } else if (clean.startsWith("tel:")) {
                            String phone = clean.substring(4).split("\\?")[0].trim();
                            if (!phone.isBlank()) {
                                links.add("Phone: " + phone);
                            }
                        } else if (clean.toLowerCase(Locale.ROOT).contains("linkedin.com")) {
                            links.add("LinkedIn: " + clean);
                        } else if (clean.toLowerCase(Locale.ROOT).contains("github.com")) {
                            links.add("GitHub: " + clean);
                        } else if (clean.toLowerCase(Locale.ROOT).contains("portfolio") || clean.toLowerCase(Locale.ROOT).contains("behance.net") || clean.toLowerCase(Locale.ROOT).contains("dribbble.com")) {
                            links.add("Portfolio: " + clean);
                        } else if (clean.startsWith("http://") || clean.startsWith("https://")) {
                            links.add("Link: " + clean);
                        }
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Failed to extract annotations from page: {}", ex.getMessage());
        }
        return links;
    }
}

