package com.hyrrapp.modules.resumeintelligence.extraction.extractor;

import com.hyrrapp.modules.resumeintelligence.extraction.config.ResumeExtractionProperties;
import com.hyrrapp.modules.resumeintelligence.extraction.model.*;
import com.hyrrapp.modules.resumeintelligence.extraction.normalizer.TextNormalizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xwpf.usermodel.*;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Deterministic text extractor for Microsoft Word OpenXML (.docx) documents using Apache POI-OOXML 5.2.5.
 * Traverses document body elements preserving paragraph order, headings, and table cells.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocxDocumentExtractor implements DocumentFormatExtractor {

    private final TextNormalizer textNormalizer;

    @Override
    public boolean supports(String extension, String mimeType) {
        if (extension != null && extension.toLowerCase(Locale.ROOT).endsWith(".docx")) {
            return true;
        }
        return mimeType != null && (mimeType.toLowerCase(Locale.ROOT).contains("wordprocessingml")
                || mimeType.toLowerCase(Locale.ROOT).contains("officedocument.word"));
    }

    @Override
    public ExtractionResult extract(Long documentId, Long candidateId, String filename, byte[] bytes, ResumeExtractionProperties properties) {
        long startTime = System.currentTimeMillis();
        List<String> warnings = new ArrayList<>();

        if (bytes == null || bytes.length == 0) {
            return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.INSUFFICIENT_TEXT,
                    "Document is empty (zero bytes)", startTime, warnings, false);
        }

        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            StringBuilder rawTextBuilder = new StringBuilder();
            int paragraphCount = 0;
            int tableCount = 0;
            boolean hasWarning = false;

            for (IBodyElement element : document.getBodyElements()) {
                if (element.getElementType() == BodyElementType.PARAGRAPH) {
                    XWPFParagraph p = (XWPFParagraph) element;
                    String text = p.getText();
                    if (text != null && !text.isBlank()) {
                        rawTextBuilder.append(text).append("\n");
                        paragraphCount++;
                    } else {
                        rawTextBuilder.append("\n");
                    }
                } else if (element.getElementType() == BodyElementType.TABLE) {
                    XWPFTable table = (XWPFTable) element;
                    tableCount++;
                    for (XWPFTableRow row : table.getRows()) {
                        List<String> cellTexts = new ArrayList<>();
                        for (XWPFTableCell cell : row.getTableCells()) {
                            String cText = cell.getText();
                            cellTexts.add(cText != null ? cText.strip() : "");
                        }
                        rawTextBuilder.append(String.join(" | ", cellTexts)).append("\n");
                    }
                    rawTextBuilder.append("\n");
                }

                if (paragraphCount > properties.getMaxParagraphs()) {
                    warnings.add("Document exceeds maximum paragraph limit (" + properties.getMaxParagraphs() + "); truncated.");
                    hasWarning = true;
                    break;
                }
            }

            if (tableCount > 0) {
                warnings.add("Preserved text from " + tableCount + " embedded tables.");
            }

            String fullRaw = rawTextBuilder.toString().trim();
            TextNormalizer.NormalizationResult norm = textNormalizer.normalize(fullRaw);
            long duration = System.currentTimeMillis() - startTime;

            ExtractionStatus status = ExtractionStatus.COMPLETED;
            if (norm.characterCount() < 20) {
                status = ExtractionStatus.INSUFFICIENT_TEXT;
                warnings.add("DOCX document contains fewer than 20 characters of extractable text.");
            } else if (hasWarning) {
                status = ExtractionStatus.COMPLETED_WITH_WARNINGS;
            }

            PageExtractionData singleDocxPage = PageExtractionData.builder()
                    .pageNumber(1)
                    .rawText(fullRaw)
                    .normalizedText(norm.normalizedText())
                    .characterCount(norm.characterCount())
                    .lineCount(norm.lineCount())
                    .build();

            ExtractionDiagnostics diagnostics = ExtractionDiagnostics.builder()
                    .extractionEngine("Apache POI-OOXML 5.2.5")
                    .processingDurationMs(duration)
                    .detectedEncoding("UTF-8")
                    .warnings(warnings)
                    .requiresOcr(false)
                    .pageCount(1)
                    .lineCount(norm.lineCount())
                    .wordCount(norm.wordCount())
                    .rawCharacterCount(fullRaw.length())
                    .normalizedCharacterCount(norm.characterCount())
                    .build();

            return ExtractionResult.builder()
                    .documentId(documentId)
                    .candidateId(candidateId)
                    .filename(filename)
                    .detectedFormat("DOCX")
                    .status(status)
                    .rawText(fullRaw)
                    .normalizedText(norm.normalizedText())
                    .pages(List.of(singleDocxPage))
                    .diagnostics(diagnostics)
                    .extractedAt(Instant.now())
                    .retryEligible(false)
                    .build();

        } catch (IOException | org.apache.poi.ooxml.POIXMLException ex) {
            log.error("Failed to parse DOCX document [{}]: {}", filename, ex.getMessage());
            return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.CORRUPTED,
                    "Malformed or corrupted Microsoft Word (.docx) document: " + ex.getMessage(),
                    startTime, warnings, false);
        } catch (Exception ex) {
            log.error("Unexpected error during DOCX extraction [{}]: {}", filename, ex.getMessage(), ex);
            return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.FAILED,
                    "Internal DOCX extraction error: " + ex.getMessage(),
                    startTime, warnings, true);
        }
    }

    private ExtractionResult buildErrorResult(Long documentId, Long candidateId, String filename,
                                              ExtractionStatus status, String reason, long startTime,
                                              List<String> warnings, boolean retryEligible) {
        warnings.add(reason);
        long duration = System.currentTimeMillis() - startTime;
        ExtractionDiagnostics diagnostics = ExtractionDiagnostics.builder()
                .extractionEngine("Apache POI-OOXML 5.2.5")
                .processingDurationMs(duration)
                .detectedEncoding("UTF-8")
                .warnings(warnings)
                .requiresOcr(false)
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
                .detectedFormat("DOCX")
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
}

