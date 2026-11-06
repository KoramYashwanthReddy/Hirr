package com.hyrrapp.modules.resumeintelligence.contact.engine;

import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldStatus;
import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldType;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactField;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic email address extractor with RFC syntax validation and deduplication.
 */
@Component
public class EmailExtractor {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern TRAILING_PUNCTUATION = Pattern.compile("[.,;:)>]+$");

    public static class EmailExtractionResult {
        private final String primaryEmail;
        private final List<String> additionalEmails;
        private final List<ExtractedContactField> evidence;

        public EmailExtractionResult(String primaryEmail, List<String> additionalEmails, List<ExtractedContactField> evidence) {
            this.primaryEmail = primaryEmail;
            this.additionalEmails = additionalEmails != null ? additionalEmails : new ArrayList<>();
            this.evidence = evidence != null ? evidence : new ArrayList<>();
        }

        public String getPrimaryEmail() { return primaryEmail; }
        public List<String> getAdditionalEmails() { return additionalEmails; }
        public List<ExtractedContactField> getEvidence() { return evidence; }
    }

    public EmailExtractionResult extractEmails(String text, String sourceSection, int lineOffset) {
        if (text == null || text.isBlank()) {
            return new EmailExtractionResult(null, Collections.emptyList(), Collections.emptyList());
        }

        List<ExtractedContactField> evidence = new ArrayList<>();
        List<String> foundEmails = new ArrayList<>();
        Set<String> normalizedSet = new HashSet<>();

        String[] lines = text.split("\r?\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int currentLineNumber = lineOffset + i + 1;

            Matcher matcher = EMAIL_PATTERN.matcher(line);
            while (matcher.find()) {
                String raw = matcher.group();
                String cleaned = TRAILING_PUNCTUATION.matcher(raw).replaceAll("").trim();
                String normalized = cleaned.toLowerCase(Locale.ROOT);

                if (isValidEmailSyntax(normalized) && normalizedSet.add(normalized)) {
                    foundEmails.add(cleaned);
                    evidence.add(ExtractedContactField.builder()
                            .fieldType(ContactFieldType.EMAIL)
                            .rawValue(raw)
                            .normalizedValue(normalized)
                            .status(ContactFieldStatus.EXTRACTED)
                            .sourceSection(sourceSection)
                            .startLine(currentLineNumber)
                            .endLine(currentLineNumber)
                            .ruleId("EMAIL_REGEX_RFC5322_SUBSET")
                            .confidenceReason("Deterministic pattern match with syntax validation")
                            .isAmbiguous(false)
                            .requiresConfirmation(false)
                            .build());
                }
            }
        }

        if (foundEmails.isEmpty()) {
            return new EmailExtractionResult(null, Collections.emptyList(), Collections.emptyList());
        }

        String primary = foundEmails.get(0);
        List<String> additional = foundEmails.size() > 1
                ? foundEmails.subList(1, foundEmails.size())
                : Collections.emptyList();

        return new EmailExtractionResult(primary, additional, evidence);
    }

    private boolean isValidEmailSyntax(String email) {
        if (email.length() > 254) return false;
        if (email.startsWith(".") || email.endsWith(".")) return false;
        if (email.contains("..")) return false;
        int atIndex = email.indexOf('@');
        if (atIndex <= 0 || atIndex == email.length() - 1) return false;
        String domain = email.substring(atIndex + 1);
        if (!domain.contains(".")) return false;
        String tld = domain.substring(domain.lastIndexOf('.') + 1);
        return tld.length() >= 2 && tld.chars().allMatch(Character::isLetter);
    }
}

