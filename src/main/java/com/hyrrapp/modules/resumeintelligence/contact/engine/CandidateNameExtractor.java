package com.hyrrapp.modules.resumeintelligence.contact.engine;

import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldStatus;
import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldType;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactField;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Deterministic candidate name extractor with false-positive exclusion heuristics.
 */
@Component
public class CandidateNameExtractor {

    private static final Set<String> EXCLUDED_TERMS = Set.of(
            // Document headers
            "resume", "curriculum vitae", "cv", "profile", "bio", "portfolio", "summary",
            "contact", "contact information", "experience", "education", "skills",
            // Common Job Titles
            "software engineer", "senior software engineer", "full stack developer", "frontend developer",
            "backend developer", "software developer", "lead developer", "principal engineer",
            "staff engineer", "tech lead", "technical lead", "engineering manager", "director of engineering",
            "data scientist", "data engineer", "product manager", "project manager", "scrum master",
            "devops engineer", "cloud architect", "solutions architect", "system administrator",
            "qa engineer", "quality assurance", "ui/ux designer", "business analyst",
            // Degree prefixes & corporate markers
            "bachelor of science", "master of science", "phd", "b.tech", "m.tech", "b.s.", "m.s.",
            "university", "college", "institute", "school", "technologies", "corporation", "inc", "llc", "ltd"
    );

    // Characters allowed in names: letters, spaces, hyphens, apostrophes, initials followed by dots
    private static final Pattern VALID_NAME_PATTERN = Pattern.compile(
            "^[\\p{L}]+(?:\\.?\\s+[\\p{L}]+|[-'\\s][\\p{L}]+)*\\.?$"
    );

    public static class NameExtractionResult {
        private final String fullName;
        private final String firstName;
        private final String lastName;
        private final boolean isAmbiguous;
        private final List<ExtractedContactField> evidence;

        public NameExtractionResult(String fullName, String firstName, String lastName,
                                    boolean isAmbiguous, List<ExtractedContactField> evidence) {
            this.fullName = fullName;
            this.firstName = firstName;
            this.lastName = lastName;
            this.isAmbiguous = isAmbiguous;
            this.evidence = evidence != null ? evidence : new ArrayList<>();
        }

        public String getFullName() { return fullName; }
        public String getFirstName() { return firstName; }
        public String getLastName() { return lastName; }
        public boolean isAmbiguous() { return isAmbiguous; }
        public List<ExtractedContactField> getEvidence() { return evidence; }
    }

    public NameExtractionResult extractName(String text, String sourceSection, int lineOffset) {
        if (text == null || text.isBlank()) {
            return new NameExtractionResult(null, null, null, false, Collections.emptyList());
        }

        List<ExtractedContactField> evidence = new ArrayList<>();
        List<CandidateNameCandidate> candidates = new ArrayList<>();

        String[] lines = text.split("\r?\n");
        int maxLinesToScan = Math.min(lines.length, 10);

        for (int i = 0; i < maxLinesToScan; i++) {
            String line = lines[i].trim();
            int currentLineNumber = lineOffset + i + 1;

            if (line.isEmpty()) continue;

            // If line contains delimiter like pipe (|) or bullet (•), inspect first token
            String nameCandidate = line;
            if (line.contains("|") || line.contains("•")) {
                String[] tokens = line.split("[|•]");
                nameCandidate = tokens[0].trim();
            }

            if (isValidNameCandidate(nameCandidate)) {
                candidates.add(new CandidateNameCandidate(nameCandidate, currentLineNumber));
            }
        }

        if (candidates.isEmpty()) {
            return new NameExtractionResult(null, null, null, false, Collections.emptyList());
        }

        CandidateNameCandidate chosen = candidates.get(0);
        boolean isAmbiguous = candidates.size() > 1 && !candidates.get(1).name.equalsIgnoreCase(chosen.name);

        String fullName = chosen.name;
        // Normalize all-caps name to Title Case (e.g. ALEXANDER HAMILTON -> Alexander Hamilton)
        if (fullName.equals(fullName.toUpperCase(Locale.ROOT)) && fullName.length() > 3) {
            String[] words = fullName.split("\\s+");
            StringBuilder titleCased = new StringBuilder();
            for (String w : words) {
                if (titleCased.length() > 0) titleCased.append(" ");
                if (w.length() > 1) {
                    titleCased.append(Character.toUpperCase(w.charAt(0)))
                              .append(w.substring(1).toLowerCase(Locale.ROOT));
                } else {
                    titleCased.append(w.toUpperCase(Locale.ROOT));
                }
            }
            fullName = titleCased.toString();
        }

        String[] nameParts = fullName.split("\\s+");
        String firstName = nameParts[0];
        String lastName = nameParts.length > 1 ? nameParts[nameParts.length - 1] : "";

        ContactFieldStatus status = isAmbiguous ? ContactFieldStatus.AMBIGUOUS : ContactFieldStatus.EXTRACTED;

        evidence.add(ExtractedContactField.builder()
                .fieldType(ContactFieldType.NAME)
                .rawValue(chosen.name)
                .normalizedValue(fullName)
                .status(status)
                .sourceSection(sourceSection)
                .startLine(chosen.lineNumber)
                .endLine(chosen.lineNumber)
                .ruleId("HEADER_NAME_HEURISTIC")
                .confidenceReason(isAmbiguous
                        ? "Multiple name candidates detected in document header"
                        : "Deterministic header line analysis with lexical title exclusion")
                .isAmbiguous(isAmbiguous)
                .requiresConfirmation(isAmbiguous)
                .build());

        return new NameExtractionResult(fullName, firstName, lastName, isAmbiguous, evidence);
    }

    private boolean isValidNameCandidate(String candidate) {
        if (candidate.length() < 3 || candidate.length() > 60) return false;

        // Disqualify if contains email, URL, or digits
        if (candidate.contains("@") || candidate.contains("http") || candidate.contains(".com") || candidate.matches(".*\\d.*")) {
            return false;
        }

        // Disqualify if matches excluded document headers, job titles, or companies
        String lower = candidate.toLowerCase(Locale.ROOT).trim();
        if (EXCLUDED_TERMS.contains(lower)) {
            return false;
        }

        for (String term : EXCLUDED_TERMS) {
            if (lower.equals(term) || lower.startsWith(term + " ") || lower.endsWith(" " + term)) {
                return false;
            }
        }

        // Must match allowed character pattern (letters, hyphens, spaces, apostrophes, initials)
        if (!VALID_NAME_PATTERN.matcher(candidate).matches()) {
            return false;
        }

        // Word count check: typically 2 to 4 words for a personal name
        String[] words = candidate.split("\\s+");
        if (words.length < 2 || words.length > 4) {
            return false;
        }

        return true;
    }

    private static class CandidateNameCandidate {
        final String name;
        final int lineNumber;

        CandidateNameCandidate(String name, int lineNumber) {
            this.name = name;
            this.lineNumber = lineNumber;
        }
    }
}
