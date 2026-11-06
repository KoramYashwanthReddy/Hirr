package com.hyrrapp.modules.resumeintelligence.extraction.extractor;

import com.hyrrapp.modules.resumeintelligence.extraction.config.ResumeExtractionProperties;
import com.hyrrapp.modules.resumeintelligence.extraction.model.*;
import com.hyrrapp.modules.resumeintelligence.extraction.normalizer.TextNormalizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Deterministic text extractor for plain text (.txt) resume documents.
 * Handles UTF-8 decoding, strips byte-order marks (BOM), and normalizes line endings.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TxtDocumentExtractor implements DocumentFormatExtractor {

    private final TextNormalizer textNormalizer;

    @Override
    public boolean supports(String extension, String mimeType) {
        if (extension != null && extension.toLowerCase(Locale.ROOT).endsWith(".txt")) {
            return true;
        }
        return mimeType != null && mimeType.toLowerCase(Locale.ROOT).contains("text/plain");
    }

    @Override
    public ExtractionResult extract(Long documentId, Long candidateId, String filename, byte[] bytes, ResumeExtractionProperties properties) {
        long startTime = System.currentTimeMillis();
        List<String> warnings = new ArrayList<>();

        if (bytes == null || bytes.length == 0) {
            return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.INSUFFICIENT_TEXT,
                    "Document is empty (zero bytes)", startTime, warnings);
        }

        // Binary check: reject null bytes or executable headers
        if (bytes.length >= 2 && bytes[0] == 0x4D && bytes[1] == 0x5A) {
            return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.CORRUPTED,
                    "File contains executable binary header (MZ) disguised as plain text", startTime, warnings);
        }
        for (byte b : bytes) {
            if (b == 0x00) {
                return buildErrorResult(documentId, candidateId, filename, ExtractionStatus.CORRUPTED,
                        "Plain text file contains invalid binary null bytes", startTime, warnings);
            }
        }

        // Safe UTF-8 decoding
        String rawText = new String(bytes, StandardCharsets.UTF_8);

        // Strip UTF-8 BOM if present
        if (rawText.startsWith("\uFEFF")) {
            rawText = rawText.substring(1);
            warnings.add("UTF-8 Byte Order Mark (BOM) detected and stripped.");
        }

        TextNormalizer.NormalizationResult norm = textNormalizer.normalize(rawText);
        long duration = System.currentTimeMillis() - startTime;

        ExtractionStatus status = ExtractionStatus.COMPLETED;
        if (norm.characterCount() < 10) {
            status = ExtractionStatus.INSUFFICIENT_TEXT;
            warnings.add("Plain text document contains fewer than 10 characters.");
        } else if (!warnings.isEmpty()) {
            status = ExtractionStatus.COMPLETED_WITH_WARNINGS;
        }

        PageExtractionData singleTxtPage = PageExtractionData.builder()
                .pageNumber(1)
                .rawText(rawText)
                .normalizedText(norm.normalizedText())
                .characterCount(norm.characterCount())
                .lineCount(norm.lineCount())
                .build();

        ExtractionDiagnostics diagnostics = ExtractionDiagnostics.builder()
                .extractionEngine("Standard UTF-8 Normalizer")
                .processingDurationMs(duration)
                .detectedEncoding("UTF-8")
                .warnings(warnings)
                .requiresOcr(false)
                .pageCount(1)
                .lineCount(norm.lineCount())
                .wordCount(norm.wordCount())
                .rawCharacterCount(rawText.length())
                .normalizedCharacterCount(norm.characterCount())
                .build();

        return ExtractionResult.builder()
                .documentId(documentId)
                .candidateId(candidateId)
                .filename(filename)
                .detectedFormat("TXT")
                .status(status)
                .rawText(rawText)
                .normalizedText(norm.normalizedText())
                .pages(List.of(singleTxtPage))
                .diagnostics(diagnostics)
                .extractedAt(Instant.now())
                .retryEligible(false)
                .build();
    }

    private ExtractionResult buildErrorResult(Long documentId, Long candidateId, String filename,
                                              ExtractionStatus status, String reason, long startTime,
                                              List<String> warnings) {
        warnings.add(reason);
        long duration = System.currentTimeMillis() - startTime;
        ExtractionDiagnostics diagnostics = ExtractionDiagnostics.builder()
                .extractionEngine("Standard UTF-8 Normalizer")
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
                .detectedFormat("TXT")
                .status(status)
                .rawText("")
                .normalizedText("")
                .pages(List.of())
                .diagnostics(diagnostics)
                .extractedAt(Instant.now())
                .failureReason(reason)
                .retryEligible(false)
                .build();
    }
}

