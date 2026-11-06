package com.hyrrapp.modules.resumeintelligence.experience.engine;

import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Deterministically resolves employment-related text blocks from Module 06 section output
 * or falls back to identifying employment section markers in full text.
 */
@Component
public class EmploymentSectionResolver {

    public static class ResolvedEmploymentSection {
        private final String sectionContent;
        private final String sectionName;
        private final int startLine;
        private final int endLine;

        public ResolvedEmploymentSection(String sectionContent, String sectionName, int startLine, int endLine) {
            this.sectionContent = sectionContent;
            this.sectionName = sectionName;
            this.startLine = startLine;
            this.endLine = endLine;
        }

        public String getSectionContent() { return sectionContent; }
        public String getSectionName() { return sectionName; }
        public int getStartLine() { return startLine; }
        public int getEndLine() { return endLine; }
    }

    public List<ResolvedEmploymentSection> resolveExperienceSections(String fullText, List<RecognizedSection> recognizedSections) {
        List<ResolvedEmploymentSection> results = new ArrayList<>();

        if (recognizedSections != null && !recognizedSections.isEmpty()) {
            for (RecognizedSection section : recognizedSections) {
                if (section.getSectionType() == SectionType.EXPERIENCE) {
                    if (section.getContent() != null && !section.getContent().isBlank()) {
                        results.add(new ResolvedEmploymentSection(
                                section.getContent(),
                                section.getOriginalHeading() != null ? section.getOriginalHeading() : "Work Experience",
                                section.getStartLine(),
                                section.getEndLine()
                        ));
                    }
                }
            }
        }

        // Fallback: if no Module 06 EXPERIENCE section was found, scan text for standard experience heading
        if (results.isEmpty() && fullText != null && !fullText.isBlank()) {
            ResolvedEmploymentSection fallback = detectFallbackExperienceSection(fullText);
            if (fallback != null) {
                results.add(fallback);
            }
        }

        return results;
    }

    private ResolvedEmploymentSection detectFallbackExperienceSection(String text) {
        String[] lines = text.split("\r?\n");
        int startIndex = -1;
        String detectedHeading = null;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim().toLowerCase(Locale.ROOT);
            if (line.equals("experience") || line.equals("work experience") || line.equals("professional experience")
                    || line.equals("employment history") || line.equals("work history") || line.equals("career history")
                    || line.startsWith("experience:") || line.startsWith("work experience:")) {
                startIndex = i;
                detectedHeading = lines[i].trim();
                break;
            }
        }

        if (startIndex == -1) {
            return null;
        }

        int endIndex = lines.length;
        // Search for next standard top-level heading to delimit end of section
        for (int i = startIndex + 1; i < lines.length; i++) {
            String line = lines[i].trim().toLowerCase(Locale.ROOT);
            if (line.equals("education") || line.equals("skills") || line.equals("projects")
                    || line.equals("certifications") || line.equals("licenses") || line.equals("publications")
                    || line.equals("languages") || line.equals("awards") || line.equals("references")) {
                endIndex = i;
                break;
            }
        }

        StringBuilder sb = new StringBuilder();
        for (int i = startIndex + 1; i < endIndex; i++) {
            sb.append(lines[i]).append("\n");
        }

        return new ResolvedEmploymentSection(sb.toString().trim(), detectedHeading, startIndex + 1, endIndex);
    }
}

