package com.hyrrapp.modules.resumeintelligence.layout.engine;

import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionDiagnostics;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.extraction.model.PageExtractionData;
import com.hyrrapp.modules.resumeintelligence.layout.enums.BlockType;
import com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutCompatibilityStatus;
import com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutProfile;
import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutAdaptationResult;
import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutBlock;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic layout adaptation engine providing:
 * - Multi-page repeated header & footer detection and stripping
 * - Multi-column layout detection and linearization (left rail / right rail)
 * - Table-based layout formatting
 * - Hard-wrap unwrapping without corrupting list items or headings
 * - Strict preservation of technical terms, programming languages, and entities
 */
@Slf4j
@Component
public class ResumeLayoutAdaptationEngineImpl implements ResumeLayoutAdaptationEngine {

    private static final int MIN_MEANINGFUL_CHAR_COUNT = 30;
    private static final Pattern FOOTER_PAGE_NUM_PATTERN = Pattern.compile(
            "^\\s*(?:page\\s+\\d+(?:\\s+(?:of|/)\\s+\\d+)?|\\d+\\s*/\\s*\\d+|-\\s*\\d+\\s*-|\\d+)\\s*$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern BULLET_PATTERN = Pattern.compile(
            "^\\s*([•*+\\-]|\u2022|\u25E6|\u25AA|\\d+\\.)\\s+.*"
    );
    private static final Pattern HEADING_PATTERN = Pattern.compile(
            "^[A-Z0-9\\s&/,-]{3,50}:?$"
    );
    private static final Pattern COLUMN_GAP_PATTERN = Pattern.compile(
            "^(.{10,60}?)\\s{4,}(.{10,})$"
    );

    @Override
    public LayoutAdaptationResult adaptLayout(ExtractionResult extractionResult) {
        long startTime = System.currentTimeMillis();
        List<String> warnings = new ArrayList<>();

        if (extractionResult == null) {
            return buildFallbackResult(null, null, null,
                    LayoutProfile.RAW_TEXT, LayoutCompatibilityStatus.FAILED,
                    "Extraction result is null", startTime, warnings);
        }

        Long docId = extractionResult.getDocumentId();
        Long candId = extractionResult.getCandidateId();

        // 1. Check for OCR requirement
        if (extractionResult.getStatus() == ExtractionStatus.REQUIRES_OCR ||
                (extractionResult.getDiagnostics() != null && extractionResult.getDiagnostics().isRequiresOcr())) {
            warnings.add("Document is image-based or scanned and requires OCR for structural layout adaptation");
            return buildFallbackResult(null, docId, candId,
                    LayoutProfile.RAW_TEXT, LayoutCompatibilityStatus.REQUIRES_OCR,
                    "", startTime, warnings);
        }

        // 2. Check for empty or insufficient text
        String textToProcess = extractionResult.getNormalizedText() != null && !extractionResult.getNormalizedText().isBlank()
                ? extractionResult.getNormalizedText()
                : extractionResult.getRawText();

        if (textToProcess == null || textToProcess.trim().length() < MIN_MEANINGFUL_CHAR_COUNT) {
            warnings.add("Document text is empty or falls below minimum character threshold (" + MIN_MEANINGFUL_CHAR_COUNT + " chars)");
            return buildFallbackResult(null, docId, candId,
                    LayoutProfile.RAW_TEXT, LayoutCompatibilityStatus.INSUFFICIENT_TEXT,
                    textToProcess != null ? textToProcess.trim() : "", startTime, warnings);
        }

        // 3. Prepare page data
        List<PageSlice> pageSlices = extractPageSlices(extractionResult, textToProcess);

        // 4. Header & Footer Detection and Stripping
        HeaderFooterAnalysisResult hfAnalysis = analyzeAndStripHeadersAndFooters(pageSlices);
        warnings.addAll(hfAnalysis.warnings);

        // 5. Layout Profile Detection & Block Construction
        LayoutProfile profile = detectLayoutProfile(hfAnalysis.cleanedPageSlices);

        List<LayoutBlock> allBlocks = new ArrayList<>();
        int orderIndex = 0;

        // If headers were stripped, record them as structural blocks
        for (LayoutBlock headerBlock : hfAnalysis.strippedHeaderBlocks) {
            headerBlock.setOrderIndex(orderIndex++);
            allBlocks.add(headerBlock);
        }

        // 6. Linearize pages according to layout profile
        StringBuilder adaptedTextBuilder = new StringBuilder();

        for (PageSlice page : hfAnalysis.cleanedPageSlices) {
            List<LayoutBlock> pageBlocks = linearizePage(page, profile);
            for (LayoutBlock block : pageBlocks) {
                block.setOrderIndex(orderIndex++);
                allBlocks.add(block);

                if (block.getBlockType() != BlockType.HEADER && block.getBlockType() != BlockType.FOOTER) {
                    if (adaptedTextBuilder.length() > 0) {
                        adaptedTextBuilder.append("\n\n");
                    }
                    adaptedTextBuilder.append(block.getText());
                }
            }
        }

        // If footers were stripped, record them as structural blocks at the end
        for (LayoutBlock footerBlock : hfAnalysis.strippedFooterBlocks) {
            footerBlock.setOrderIndex(orderIndex++);
            allBlocks.add(footerBlock);
        }

        // 7. Determine final compatibility status
        LayoutCompatibilityStatus status;
        if (profile == LayoutProfile.MULTI_COLUMN_LEFT_RAIL ||
                profile == LayoutProfile.MULTI_COLUMN_RIGHT_RAIL ||
                profile == LayoutProfile.MULTI_COLUMN_EQUAL) {
            status = LayoutCompatibilityStatus.MULTI_COLUMN_ADAPTED;
        } else if (profile == LayoutProfile.TABLE_BASED_LAYOUT ||
                hfAnalysis.strippedHeadersCount > 0 ||
                hfAnalysis.strippedFootersCount > 0) {
            status = LayoutCompatibilityStatus.COMPATIBLE_WITH_ADAPTATIONS;
        } else {
            status = LayoutCompatibilityStatus.COMPATIBLE;
        }

        long duration = System.currentTimeMillis() - startTime;

        return LayoutAdaptationResult.builder()
                .documentId(docId)
                .candidateId(candId)
                .layoutProfile(profile)
                .compatibilityStatus(status)
                .adaptedText(adaptedTextBuilder.toString())
                .structuralBlocks(allBlocks)
                .strippedHeadersCount(hfAnalysis.strippedHeadersCount)
                .strippedFootersCount(hfAnalysis.strippedFootersCount)
                .warnings(warnings)
                .durationMs(duration)
                .adaptedAt(Instant.now())
                .build();
    }

    @Override
    public LayoutAdaptationResult adaptLayoutFromEntity(ResumeExtractionResultEntity entity) {
        if (entity == null) {
            return buildFallbackResult(null, null, null,
                    LayoutProfile.RAW_TEXT, LayoutCompatibilityStatus.FAILED,
                    "Extraction entity is null", System.currentTimeMillis(), List.of("Extraction entity is null"));
        }

        ExtractionResult synthetic = ExtractionResult.builder()
                .documentId(entity.getDocument() != null ? entity.getDocument().getId() : null)
                .candidateId(entity.getCandidate() != null ? entity.getCandidate().getId() : null)
                .filename(entity.getDocument() != null ? entity.getDocument().getOriginalFilename() : "resume.pdf")
                .detectedFormat(entity.getDetectedFormat())
                .status(ExtractionStatus.valueOf(entity.getStatus()))
                .rawText(entity.getRawText())
                .normalizedText(entity.getNormalizedText())
                .pages(List.of())
                .diagnostics(ExtractionDiagnostics.builder()
                        .pageCount(entity.getPageCount())
                        .requiresOcr(Boolean.TRUE.equals(entity.getRequiresOcr()))
                        .build())
                .extractedAt(Instant.now())
                .build();

        LayoutAdaptationResult res = adaptLayout(synthetic);
        return LayoutAdaptationResult.builder()
                .resumeVersionId(entity.getResumeVersion() != null ? entity.getResumeVersion().getId() : null)
                .documentId(res.getDocumentId())
                .candidateId(res.getCandidateId())
                .layoutProfile(res.getLayoutProfile())
                .compatibilityStatus(res.getCompatibilityStatus())
                .adaptedText(res.getAdaptedText())
                .structuralBlocks(res.getStructuralBlocks())
                .strippedHeadersCount(res.getStrippedHeadersCount())
                .strippedFootersCount(res.getStrippedFootersCount())
                .warnings(res.getWarnings())
                .durationMs(res.getDurationMs())
                .adaptedAt(res.getAdaptedAt())
                .build();
    }

    // -------------------------------------------------------------------------
    // Internal Helper Structures and Methods
    // -------------------------------------------------------------------------

    private static class PageSlice {
        int pageNumber;
        List<String> lines = new ArrayList<>();

        PageSlice(int pageNumber) {
            this.pageNumber = pageNumber;
        }
    }

    private static class HeaderFooterAnalysisResult {
        List<PageSlice> cleanedPageSlices = new ArrayList<>();
        List<LayoutBlock> strippedHeaderBlocks = new ArrayList<>();
        List<LayoutBlock> strippedFooterBlocks = new ArrayList<>();
        int strippedHeadersCount = 0;
        int strippedFootersCount = 0;
        List<String> warnings = new ArrayList<>();
    }

    private List<PageSlice> extractPageSlices(ExtractionResult result, String fullText) {
        List<PageSlice> slices = new ArrayList<>();

        if (result.getPages() != null && !result.getPages().isEmpty()) {
            for (PageExtractionData pageData : result.getPages()) {
                PageSlice slice = new PageSlice(pageData.getPageNumber());
                String pText = pageData.getNormalizedText() != null && !pageData.getNormalizedText().isBlank()
                        ? pageData.getNormalizedText()
                        : pageData.getRawText();
                if (pText != null) {
                    String[] rawLines = pText.split("\r?\n");
                    for (String line : rawLines) {
                        slice.lines.add(line);
                    }
                }
                slices.add(slice);
            }
        } else {
            // Split fullText by form feeds or newline blocks if multi-page markers exist
            String[] rawLines = fullText.split("\r?\n");
            PageSlice slice = new PageSlice(1);
            for (String line : rawLines) {
                slice.lines.add(line);
            }
            slices.add(slice);
        }

        return slices;
    }

    private HeaderFooterAnalysisResult analyzeAndStripHeadersAndFooters(List<PageSlice> slices) {
        HeaderFooterAnalysisResult result = new HeaderFooterAnalysisResult();

        if (slices.isEmpty()) {
            return result;
        }

        // Identify repeated top lines from page 1 across subsequent pages
        Set<String> potentialHeaderLines = new HashSet<>();
        if (!slices.isEmpty() && slices.get(0).lines.size() >= 1) {
            // Take top 3 non-blank lines from page 1 as potential candidate banner
            int count = 0;
            for (String l : slices.get(0).lines) {
                String trimmed = l.trim();
                if (!trimmed.isEmpty()) {
                    potentialHeaderLines.add(trimmed.toLowerCase(Locale.ROOT));
                    count++;
                    if (count >= 3) break;
                }
            }
        }

        for (int pIdx = 0; pIdx < slices.size(); pIdx++) {
            PageSlice originalPage = slices.get(pIdx);
            PageSlice cleanedPage = new PageSlice(originalPage.pageNumber);
            List<String> currentLines = new ArrayList<>(originalPage.lines);

            // Strip footers first (check bottom 1-3 lines)
            while (!currentLines.isEmpty()) {
                int lastIdx = currentLines.size() - 1;
                String lastLine = currentLines.get(lastIdx).trim();
                if (lastLine.isEmpty()) {
                    currentLines.remove(lastIdx);
                    continue;
                }

                if (isFooterLine(lastLine, originalPage.pageNumber, slices.size())) {
                    result.strippedFootersCount++;
                    result.strippedFooterBlocks.add(LayoutBlock.builder()
                            .pageNumber(originalPage.pageNumber)
                            .blockType(BlockType.FOOTER)
                            .text(lastLine)
                            .columnRole("FOOTER")
                            .lineCount(1)
                            .build());
                    currentLines.remove(lastIdx);
                } else {
                    break;
                }
            }

            // Strip repeated headers on pages 2+
            if (pIdx > 0) {
                int headerCheckCount = 0;
                while (!currentLines.isEmpty() && headerCheckCount < 4) {
                    String firstLine = currentLines.get(0).trim();
                    if (firstLine.isEmpty()) {
                        currentLines.remove(0);
                        continue;
                    }

                    headerCheckCount++;
                    String lower = firstLine.toLowerCase(Locale.ROOT);
                    if (potentialHeaderLines.contains(lower) || isHeaderPattern(firstLine, originalPage.pageNumber)) {
                        result.strippedHeadersCount++;
                        result.strippedHeaderBlocks.add(LayoutBlock.builder()
                                .pageNumber(originalPage.pageNumber)
                                .blockType(BlockType.HEADER)
                                .text(firstLine)
                                .columnRole("HEADER")
                                .lineCount(1)
                                .build());
                        currentLines.remove(0);
                    } else {
                        break;
                    }
                }
            }

            cleanedPage.lines = currentLines;
            result.cleanedPageSlices.add(cleanedPage);
        }

        if (result.strippedHeadersCount > 0) {
            result.warnings.add("Detected and stripped " + result.strippedHeadersCount + " repeated page header lines");
        }
        if (result.strippedFootersCount > 0) {
            result.warnings.add("Detected and stripped " + result.strippedFootersCount + " running footer / page number lines");
        }

        return result;
    }

    private boolean isFooterLine(String line, int pageNum, int totalPages) {
        if (FOOTER_PAGE_NUM_PATTERN.matcher(line).matches()) {
            return true;
        }
        String lower = line.toLowerCase(Locale.ROOT);
        if (lower.contains("page " + pageNum) && line.length() < 40) {
            return true;
        }
        if ((lower.contains("confidential") || lower.contains("curriculum vitae") || lower.contains("resume"))
                && lower.contains(String.valueOf(pageNum)) && line.length() < 50) {
            return true;
        }
        return false;
    }

    private boolean isHeaderPattern(String line, int pageNum) {
        String lower = line.toLowerCase(Locale.ROOT);
        return (lower.contains("page " + pageNum) || lower.contains("page " + pageNum + " of")) && line.length() < 60;
    }

    private LayoutProfile detectLayoutProfile(List<PageSlice> pages) {
        int tableLineCount = 0;
        int columnGapLineCount = 0;
        int totalNonBlankLines = 0;
        List<Double> columnSplitPercentages = new ArrayList<>();

        for (PageSlice page : pages) {
            for (String line : page.lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) continue;
                totalNonBlankLines++;

                // Table marker detection
                if (line.contains(" | ") || (line.startsWith("|") && line.endsWith("|")) || line.startsWith("+---")) {
                    tableLineCount++;
                }

                // Column gap detection
                Matcher gapMatcher = COLUMN_GAP_PATTERN.matcher(line);
                if (gapMatcher.find()) {
                    columnGapLineCount++;
                    int leftLen = gapMatcher.group(1).length();
                    int totalLen = line.length();
                    double pct = (double) leftLen / (double) totalLen;
                    columnSplitPercentages.add(pct);
                }
            }
        }

        if (totalNonBlankLines == 0) {
            return LayoutProfile.RAW_TEXT;
        }

        // Table threshold: >= 15% of lines are table rows or explicit table markers
        if (tableLineCount >= 3 && (double) tableLineCount / totalNonBlankLines >= 0.15) {
            return LayoutProfile.TABLE_BASED_LAYOUT;
        }

        // Multi-column threshold: >= 3 lines with consistent column gutters
        if (columnGapLineCount >= 3) {
            double avgSplit = columnSplitPercentages.stream().mapToDouble(Double::doubleValue).average().orElse(0.5);
            if (avgSplit < 0.42) {
                return LayoutProfile.MULTI_COLUMN_LEFT_RAIL;
            } else if (avgSplit > 0.58) {
                return LayoutProfile.MULTI_COLUMN_RIGHT_RAIL;
            } else {
                return LayoutProfile.MULTI_COLUMN_EQUAL;
            }
        }

        return LayoutProfile.SINGLE_COLUMN;
    }

    private List<LayoutBlock> linearizePage(PageSlice page, LayoutProfile profile) {
        List<LayoutBlock> blocks = new ArrayList<>();

        if (profile == LayoutProfile.MULTI_COLUMN_LEFT_RAIL ||
                profile == LayoutProfile.MULTI_COLUMN_RIGHT_RAIL ||
                profile == LayoutProfile.MULTI_COLUMN_EQUAL) {

            // Partition lines into multi-column sections and banner sections
            List<String> bannerLines = new ArrayList<>();
            List<String> leftColumnLines = new ArrayList<>();
            List<String> rightColumnLines = new ArrayList<>();
            boolean insideColumnSection = false;

            for (String line : page.lines) {
                Matcher matcher = COLUMN_GAP_PATTERN.matcher(line);
                if (matcher.find()) {
                    insideColumnSection = true;
                    leftColumnLines.add(matcher.group(1).trim());
                    rightColumnLines.add(matcher.group(2).trim());
                } else {
                    if (insideColumnSection && !line.trim().isEmpty()) {
                        // After a multi-column block, lines may belong to right or left rail or trailing section
                        // If it starts with bullet or lowercase, append to right column
                        if (isBullet(line) || Character.isLowerCase(line.trim().charAt(0))) {
                            rightColumnLines.add(line.trim());
                        } else {
                            bannerLines.add(line.trim());
                        }
                    } else if (!line.trim().isEmpty()) {
                        bannerLines.add(line.trim());
                    }
                }
            }

            // Flush banner lines (e.g. candidate name, contact, summary at top)
            if (!bannerLines.isEmpty()) {
                blocks.addAll(buildBlocksFromLines(bannerLines, page.pageNumber, "MAIN"));
            }

            // Flush Left Column as a cohesive column block
            if (!leftColumnLines.isEmpty()) {
                String leftText = String.join("\n", leftColumnLines);
                blocks.add(LayoutBlock.builder()
                        .pageNumber(page.pageNumber)
                        .blockType(BlockType.COLUMN_BLOCK)
                        .text(leftText)
                        .columnRole("LEFT_RAIL")
                        .lineCount(leftColumnLines.size())
                        .build());
            }

            // Flush Right Column as a cohesive column block
            if (!rightColumnLines.isEmpty()) {
                String rightText = String.join("\n", rightColumnLines);
                blocks.add(LayoutBlock.builder()
                        .pageNumber(page.pageNumber)
                        .blockType(BlockType.COLUMN_BLOCK)
                        .text(rightText)
                        .columnRole("RIGHT_RAIL")
                        .lineCount(rightColumnLines.size())
                        .build());
            }

        } else if (profile == LayoutProfile.TABLE_BASED_LAYOUT) {
            // Process lines, grouping table rows into TABLE_ROW blocks and regular text
            List<String> accumulatedTableLines = new ArrayList<>();

            for (String line : page.lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    if (!accumulatedTableLines.isEmpty()) {
                        blocks.add(buildTableRowBlock(accumulatedTableLines, page.pageNumber));
                        accumulatedTableLines.clear();
                    }
                    continue;
                }

                if (trimmed.contains(" | ") || (trimmed.startsWith("|") && trimmed.endsWith("|"))) {
                    accumulatedTableLines.add(trimmed);
                } else {
                    if (!accumulatedTableLines.isEmpty()) {
                        blocks.add(buildTableRowBlock(accumulatedTableLines, page.pageNumber));
                        accumulatedTableLines.clear();
                    }
                    blocks.addAll(buildBlocksFromLines(List.of(trimmed), page.pageNumber, "MAIN"));
                }
            }

            if (!accumulatedTableLines.isEmpty()) {
                blocks.add(buildTableRowBlock(accumulatedTableLines, page.pageNumber));
            }

        } else {
            // SINGLE_COLUMN or RAW_TEXT
            List<String> nonBlankLines = new ArrayList<>();
            for (String line : page.lines) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty()) {
                    nonBlankLines.add(trimmed);
                }
            }
            blocks.addAll(buildBlocksFromLines(nonBlankLines, page.pageNumber, "MAIN"));
        }

        return blocks;
    }

    private LayoutBlock buildTableRowBlock(List<String> tableLines, int pageNum) {
        String content = String.join("\n", tableLines);
        return LayoutBlock.builder()
                .pageNumber(pageNum)
                .blockType(BlockType.TABLE_ROW)
                .text(content)
                .columnRole("TABLE")
                .lineCount(tableLines.size())
                .build();
    }

    private List<LayoutBlock> buildBlocksFromLines(List<String> lines, int pageNum, String role) {
        List<LayoutBlock> blocks = new ArrayList<>();
        List<String> paragraphBuffer = new ArrayList<>();

        for (String line : lines) {
            if (isHeading(line)) {
                // Flush paragraph buffer
                if (!paragraphBuffer.isEmpty()) {
                    blocks.add(flushParagraph(paragraphBuffer, pageNum, role));
                    paragraphBuffer.clear();
                }
                blocks.add(LayoutBlock.builder()
                        .pageNumber(pageNum)
                        .blockType(BlockType.HEADING)
                        .text(line)
                        .columnRole(role)
                        .lineCount(1)
                        .build());
            } else if (isBullet(line)) {
                // Flush paragraph buffer
                if (!paragraphBuffer.isEmpty()) {
                    blocks.add(flushParagraph(paragraphBuffer, pageNum, role));
                    paragraphBuffer.clear();
                }
                blocks.add(LayoutBlock.builder()
                        .pageNumber(pageNum)
                        .blockType(BlockType.LIST_ITEM)
                        .text(line)
                        .columnRole(role)
                        .lineCount(1)
                        .build());
            } else {
                paragraphBuffer.add(line);
            }
        }

        if (!paragraphBuffer.isEmpty()) {
            blocks.add(flushParagraph(paragraphBuffer, pageNum, role));
        }

        return blocks;
    }

    private LayoutBlock flushParagraph(List<String> lines, int pageNum, String role) {
        // Hard-wrap unwrapping heuristic:
        // Join lines with a single space if previous line doesn't end with terminal punctuation
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            String curr = lines.get(i);
            if (i > 0) {
                String prev = lines.get(i - 1);
                char lastChar = prev.charAt(prev.length() - 1);
                if (lastChar == '.' || lastChar == '!' || lastChar == '?' || lastChar == ':') {
                    sb.append("\n").append(curr);
                } else {
                    sb.append(" ").append(curr);
                }
            } else {
                sb.append(curr);
            }
        }

        return LayoutBlock.builder()
                .pageNumber(pageNum)
                .blockType(BlockType.PARAGRAPH)
                .text(sb.toString())
                .columnRole(role)
                .lineCount(lines.size())
                .build();
    }

    private boolean isHeading(String line) {
        return HEADING_PATTERN.matcher(line).matches() && line.length() < 50 && !line.contains(". ");
    }

    private boolean isBullet(String line) {
        return BULLET_PATTERN.matcher(line).matches();
    }

    private LayoutAdaptationResult buildFallbackResult(Long versionId, Long docId, Long candId,
                                                      LayoutProfile profile, LayoutCompatibilityStatus status,
                                                      String text, long startTime, List<String> warnings) {
        long duration = System.currentTimeMillis() - startTime;
        return LayoutAdaptationResult.builder()
                .resumeVersionId(versionId)
                .documentId(docId)
                .candidateId(candId)
                .layoutProfile(profile)
                .compatibilityStatus(status)
                .adaptedText(text)
                .structuralBlocks(List.of())
                .strippedHeadersCount(0)
                .strippedFootersCount(0)
                .warnings(warnings)
                .durationMs(duration)
                .adaptedAt(Instant.now())
                .build();
    }
}

