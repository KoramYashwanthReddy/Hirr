package com.hyrrapp.modules.resumeintelligence.extraction.dto;

import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionDiagnostics;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.extraction.model.PageExtractionData;
import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.List;

/**
 * Public response DTO summarizing resume document extraction status and normalized text.
 */
@Value
@Builder
public class ExtractionResultDto {
    Long documentId;
    Long candidateId;
    String filename;
    String detectedFormat;
    ExtractionStatus status;
    String normalizedText;
    int pageCount;
    int lineCount;
    int wordCount;
    int characterCount;
    List<PageExtractionData> pages;
    ExtractionDiagnostics diagnostics;
    Instant extractedAt;
    String failureReason;
    boolean retryEligible;

    public static ExtractionResultDto fromResult(ExtractionResult result) {
        if (result == null) return null;
        ExtractionDiagnostics diag = result.getDiagnostics();
        return ExtractionResultDto.builder()
                .documentId(result.getDocumentId())
                .candidateId(result.getCandidateId())
                .filename(result.getFilename())
                .detectedFormat(result.getDetectedFormat())
                .status(result.getStatus())
                .normalizedText(result.getNormalizedText())
                .pageCount(diag != null ? diag.getPageCount() : (result.getPages() != null ? result.getPages().size() : 1))
                .lineCount(diag != null ? diag.getLineCount() : 0)
                .wordCount(diag != null ? diag.getWordCount() : 0)
                .characterCount(diag != null ? diag.getNormalizedCharacterCount() : (result.getNormalizedText() != null ? result.getNormalizedText().length() : 0))
                .pages(result.getPages())
                .diagnostics(diag)
                .extractedAt(result.getExtractedAt())
                .failureReason(result.getFailureReason())
                .retryEligible(result.isRetryEligible())
                .build();
    }

    public static ExtractionResultDto fromEntity(com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity entity) {
        if (entity == null) return null;
        ExtractionStatus st;
        try {
            st = ExtractionStatus.valueOf(entity.getStatus());
        } catch (Exception e) {
            st = ExtractionStatus.FAILED;
        }

        List<String> warningsList = entity.getWarnings() != null && !entity.getWarnings().isBlank()
                ? List.of(entity.getWarnings().split("\n"))
                : List.of();

        ExtractionDiagnostics diag = ExtractionDiagnostics.builder()
                .extractionEngine(entity.getExtractionEngine())
                .processingDurationMs(entity.getDurationMs())
                .pageCount(entity.getPageCount())
                .lineCount(entity.getLineCount())
                .wordCount(entity.getWordCount())
                .normalizedCharacterCount(entity.getCharacterCount())
                .requiresOcr(Boolean.TRUE.equals(entity.getRequiresOcr()))
                .warnings(warningsList)
                .build();

        return ExtractionResultDto.builder()
                .documentId(entity.getDocument() != null ? entity.getDocument().getId() : null)
                .candidateId(entity.getCandidate() != null ? entity.getCandidate().getId() : null)
                .filename(entity.getDocument() != null ? entity.getDocument().getOriginalFilename() : "resume")
                .detectedFormat(entity.getDetectedFormat())
                .status(st)
                .normalizedText(entity.getNormalizedText())
                .pageCount(entity.getPageCount())
                .lineCount(entity.getLineCount())
                .wordCount(entity.getWordCount())
                .characterCount(entity.getCharacterCount())
                .pages(List.of())
                .diagnostics(diag)
                .extractedAt(entity.getExtractedAt() != null ? entity.getExtractedAt().atZone(java.time.ZoneId.systemDefault()).toInstant() : Instant.now())
                .failureReason(entity.getFailureReason())
                .retryEligible(false)
                .build();
    }
}

