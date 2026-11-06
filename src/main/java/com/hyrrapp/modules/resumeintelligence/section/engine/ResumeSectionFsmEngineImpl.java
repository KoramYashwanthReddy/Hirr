package com.hyrrapp.modules.resumeintelligence.section.engine;

import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutAdaptationResult;
import com.hyrrapp.modules.resumeintelligence.section.enums.FsmState;
import com.hyrrapp.modules.resumeintelligence.section.enums.HeadingMatchType;
import com.hyrrapp.modules.resumeintelligence.section.enums.RecognitionStatus;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import com.hyrrapp.modules.resumeintelligence.section.model.SectionRecognitionResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;

/**
 * Deterministic Finite-State-Machine engine for resume section recognition and content segmentation.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ResumeSectionFsmEngineImpl implements ResumeSectionFsmEngine {

    private static final String ENGINE_VERSION = "1.0.0";
    private static final int MIN_TEXT_LENGTH = 20;

    private final ResumeSectionHeadingDictionary headingDictionary;

    @Override
    public SectionRecognitionResult recognizeSections(LayoutAdaptationResult layoutResult) {
        if (layoutResult == null) {
            return buildEmptyResult(null, null, null, "Layout adaptation result is null", System.currentTimeMillis());
        }

        String text = layoutResult.getAdaptedText();
        return recognizeSectionsFromText(
                layoutResult.getResumeVersionId(),
                layoutResult.getDocumentId(),
                layoutResult.getCandidateId(),
                text
        );
    }

    @Override
    public SectionRecognitionResult recognizeSectionsFromText(Long resumeVersionId, Long documentId,
                                                              Long candidateId, String normalizedText) {
        long startTime = System.currentTimeMillis();
        List<String> warnings = new ArrayList<>();

        if (normalizedText == null || normalizedText.trim().length() < MIN_TEXT_LENGTH) {
            return buildEmptyResult(resumeVersionId, documentId, candidateId,
                    "Document text is empty or too short for section recognition (< " + MIN_TEXT_LENGTH + " chars)",
                    startTime);
        }

        String[] rawLines = normalizedText.split("\r?\n");
        List<RecognizedSection> recognizedSections = new ArrayList<>();
        List<String> preambleLines = new ArrayList<>();
        int preambleStartLine = 1;

        // FSM Working State
        FsmState currentState = FsmState.INITIAL;
        SectionBuilder currentSection = null;
        int currentOrderIndex = 0;

        for (int lineIdx = 0; lineIdx < rawLines.length; lineIdx++) {
            int lineNum = lineIdx + 1;
            String line = rawLines[lineIdx];
            String trimmed = line.trim();

            ResumeSectionHeadingDictionary.HeadingEvaluation eval = headingDictionary.evaluateHeading(trimmed);

            if (eval.isHeading()) {
                // State Transition: Flush preceding state
                if (currentState == FsmState.IN_SECTION && currentSection != null) {
                    recognizedSections.add(currentSection.build(lineNum - 1));
                    currentSection = null;
                } else if ((currentState == FsmState.INITIAL || currentState == FsmState.PREAMBLE) && !preambleLines.isEmpty()) {
                    // Finalize preamble before entering first recognized heading
                    SectionType preambleType = detectPreambleType(preambleLines);
                    recognizedSections.add(RecognizedSection.builder()
                            .orderIndex(currentOrderIndex++)
                            .sectionType(preambleType)
                            .originalHeading(preambleType == SectionType.CONTACT ? "Contact Information" : "Preamble")
                            .normalizedHeading(preambleType.name().toLowerCase(Locale.ROOT))
                            .content(String.join("\n", preambleLines).trim())
                            .lineCount(preambleLines.size())
                            .startLine(preambleStartLine)
                            .endLine(lineNum - 1)
                            .matchType(HeadingMatchType.PREAMBLE)
                            .confidenceReason("Content preceding first recognized section heading")
                            .build());
                    preambleLines.clear();
                }

                // Transition to IN_SECTION with new heading
                currentState = FsmState.IN_SECTION;
                currentSection = new SectionBuilder(
                        currentOrderIndex++,
                        eval.getSectionType(),
                        trimmed,
                        eval.getNormalizedHeading(),
                        eval.getMatchType(),
                        eval.getMatchReason(),
                        lineNum
                );

            } else {
                // Non-heading content line
                if (currentState == FsmState.INITIAL) {
                    if (!trimmed.isEmpty()) {
                        currentState = FsmState.PREAMBLE;
                        preambleStartLine = lineNum;
                        preambleLines.add(line);
                    }
                } else if (currentState == FsmState.PREAMBLE) {
                    preambleLines.add(line);
                } else if (currentState == FsmState.IN_SECTION && currentSection != null) {
                    currentSection.addLine(line);
                }
            }
        }

        // Finalize trailing section or trailing preamble
        if (currentState == FsmState.IN_SECTION && currentSection != null) {
            recognizedSections.add(currentSection.build(rawLines.length));
            currentState = FsmState.COMPLETED;
        } else if ((currentState == FsmState.INITIAL || currentState == FsmState.PREAMBLE) && !preambleLines.isEmpty()) {
            // Entire document had no recognized headings
            SectionType preambleType = detectPreambleType(preambleLines);
            recognizedSections.add(RecognizedSection.builder()
                    .orderIndex(currentOrderIndex++)
                    .sectionType(preambleType)
                    .originalHeading(preambleType == SectionType.CONTACT ? "Contact Information" : "Unclassified Document")
                    .normalizedHeading(preambleType.name().toLowerCase(Locale.ROOT))
                    .content(String.join("\n", preambleLines).trim())
                    .lineCount(preambleLines.size())
                    .startLine(preambleStartLine)
                    .endLine(rawLines.length)
                    .matchType(HeadingMatchType.PREAMBLE)
                    .confidenceReason("Single-block document without standard section headings")
                    .build());
            warnings.add("No explicit standard section headings recognized; entire text segmented into general content");
            currentState = FsmState.COMPLETED;
        }

        // Diagnostics: Check repeated sections
        Map<SectionType, Integer> sectionCounts = new HashMap<>();
        List<String> detectedTypeNames = new ArrayList<>();
        for (RecognizedSection s : recognizedSections) {
            sectionCounts.put(s.getSectionType(), sectionCounts.getOrDefault(s.getSectionType(), 0) + 1);
            if (!detectedTypeNames.contains(s.getSectionType().name())) {
                detectedTypeNames.add(s.getSectionType().name());
            }
        }

        for (Map.Entry<SectionType, Integer> entry : sectionCounts.entrySet()) {
            if (entry.getValue() > 1 && entry.getKey() != SectionType.UNKNOWN && entry.getKey() != SectionType.PREAMBLE) {
                warnings.add("Detected " + entry.getValue() + " distinct " + entry.getKey().getDisplayName() +
                        " sections; all segments preserved in sequential order");
            }
        }

        // Diagnostics: Check essential sections
        checkMissingEssential(sectionCounts, SectionType.EXPERIENCE, warnings);
        checkMissingEssential(sectionCounts, SectionType.SKILLS, warnings);
        checkMissingEssential(sectionCounts, SectionType.EDUCATION, warnings);

        RecognitionStatus status;
        if (recognizedSections.isEmpty()) {
            status = RecognitionStatus.EMPTY_INPUT;
            warnings.add("No sections could be recognized from document text");
        } else if (!warnings.isEmpty()) {
            status = RecognitionStatus.COMPLETED_WITH_WARNINGS;
        } else {
            status = RecognitionStatus.COMPLETED;
        }

        long duration = System.currentTimeMillis() - startTime;

        return SectionRecognitionResult.builder()
                .resumeVersionId(resumeVersionId)
                .documentId(documentId)
                .candidateId(candidateId)
                .status(status)
                .engineVersion(ENGINE_VERSION)
                .sectionsCount(recognizedSections.size())
                .sectionsDetected(detectedTypeNames)
                .sections(recognizedSections)
                .unclassifiedContent(preambleLines.isEmpty() ? null : String.join("\n", preambleLines).trim())
                .warnings(warnings)
                .durationMs(duration)
                .recognizedAt(Instant.now())
                .build();
    }

    private SectionType detectPreambleType(List<String> lines) {
        String fullPreamble = String.join("\n", lines).toLowerCase(Locale.ROOT);
        if (fullPreamble.contains("@") || fullPreamble.contains("phone") || fullPreamble.contains("linkedin") ||
                fullPreamble.contains("github") || fullPreamble.matches(".*\\b\\d{3}[-.]?\\d{3}[-.]?\\d{4}\\b.*")) {
            return SectionType.CONTACT;
        }
        return SectionType.PREAMBLE;
    }

    private void checkMissingEssential(Map<SectionType, Integer> counts, SectionType essential, List<String> warnings) {
        if (!counts.containsKey(essential) || counts.get(essential) == 0) {
            warnings.add("Missing expected " + essential.getDisplayName() + " section; content may be in other sections or unclassified preamble");
        }
    }

    private SectionRecognitionResult buildEmptyResult(Long versionId, Long docId, Long candId,
                                                      String warning, long startTime) {
        long duration = System.currentTimeMillis() - startTime;
        return SectionRecognitionResult.builder()
                .resumeVersionId(versionId)
                .documentId(docId)
                .candidateId(candId)
                .status(RecognitionStatus.EMPTY_INPUT)
                .engineVersion(ENGINE_VERSION)
                .sectionsCount(0)
                .sectionsDetected(List.of())
                .sections(List.of())
                .unclassifiedContent("")
                .warnings(List.of(warning))
                .durationMs(duration)
                .recognizedAt(Instant.now())
                .build();
    }

    // -------------------------------------------------------------------------
    // Helper builder for an active section during FSM execution
    // -------------------------------------------------------------------------
    private static class SectionBuilder {
        private final int orderIndex;
        private final SectionType sectionType;
        private final String originalHeading;
        private final String normalizedHeading;
        private final HeadingMatchType matchType;
        private final String confidenceReason;
        private final int startLine;
        private final List<String> lines = new ArrayList<>();

        SectionBuilder(int orderIndex, SectionType sectionType, String originalHeading,
                       String normalizedHeading, HeadingMatchType matchType, String confidenceReason, int startLine) {
            this.orderIndex = orderIndex;
            this.sectionType = sectionType;
            this.originalHeading = originalHeading;
            this.normalizedHeading = normalizedHeading;
            this.matchType = matchType;
            this.confidenceReason = confidenceReason;
            this.startLine = startLine;
        }

        void addLine(String line) {
            lines.add(line);
        }

        RecognizedSection build(int endLine) {
            // Trim leading and trailing empty lines from content
            while (!lines.isEmpty() && lines.get(0).trim().isEmpty()) {
                lines.remove(0);
            }
            while (!lines.isEmpty() && lines.get(lines.size() - 1).trim().isEmpty()) {
                lines.remove(lines.size() - 1);
            }

            String content = String.join("\n", lines);
            return RecognizedSection.builder()
                    .orderIndex(orderIndex)
                    .sectionType(sectionType)
                    .originalHeading(originalHeading)
                    .normalizedHeading(normalizedHeading)
                    .content(content)
                    .lineCount(lines.size())
                    .startLine(startLine)
                    .endLine(endLine)
                    .matchType(matchType)
                    .confidenceReason(confidenceReason)
                    .build();
        }
    }
}

