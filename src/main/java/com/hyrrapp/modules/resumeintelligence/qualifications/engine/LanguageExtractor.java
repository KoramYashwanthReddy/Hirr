package com.hyrrapp.modules.resumeintelligence.qualifications.engine;

import com.hyrrapp.modules.resumeintelligence.qualifications.enums.LanguageProficiency;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedLanguageRecord;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic rule-based extractor for spoken and written natural languages,
 * explicit proficiency levels, modalities (reading/writing/speaking), and native language status.
 * Strictly avoids false-positive collisions with programming languages.
 */
@Component
public class LanguageExtractor {

    private static final Map<String, String> CANONICAL_LANGUAGES = Map.ofEntries(
            Map.entry("english", "English"),
            Map.entry("spanish", "Spanish"),
            Map.entry("espanol", "Spanish"),
            Map.entry("french", "French"),
            Map.entry("francais", "French"),
            Map.entry("german", "German"),
            Map.entry("deutsch", "German"),
            Map.entry("chinese", "Chinese"),
            Map.entry("mandarin", "Mandarin"),
            Map.entry("cantonese", "Cantonese"),
            Map.entry("japanese", "Japanese"),
            Map.entry("korean", "Korean"),
            Map.entry("hindi", "Hindi"),
            Map.entry("arabic", "Arabic"),
            Map.entry("portuguese", "Portuguese"),
            Map.entry("russian", "Russian"),
            Map.entry("italian", "Italian"),
            Map.entry("dutch", "Dutch"),
            Map.entry("polish", "Polish"),
            Map.entry("turkish", "Turkish"),
            Map.entry("swedish", "Swedish"),
            Map.entry("vietnamese", "Vietnamese"),
            Map.entry("tagalog", "Tagalog"),
            Map.entry("filipino", "Filipino"),
            Map.entry("tamil", "Tamil"),
            Map.entry("telugu", "Telugu"),
            Map.entry("bengali", "Bengali"),
            Map.entry("marathi", "Marathi"),
            Map.entry("gujarati", "Gujarati"),
            Map.entry("urdu", "Urdu"),
            Map.entry("punjabi", "Punjabi"),
            Map.entry("malayalam", "Malayalam"),
            Map.entry("kannada", "Kannada"),
            Map.entry("indonesian", "Indonesian"),
            Map.entry("malay", "Malay"),
            Map.entry("thai", "Thai"),
            Map.entry("greek", "Greek"),
            Map.entry("hebrew", "Hebrew"),
            Map.entry("czech", "Czech"),
            Map.entry("hungarian", "Hungarian"),
            Map.entry("romanian", "Romanian"),
            Map.entry("danish", "Danish"),
            Map.entry("norwegian", "Norwegian"),
            Map.entry("finnish", "Finnish"),
            Map.entry("latin", "Latin")
    );

    // Explicitly disqualified programming languages that often appear near languages or skills
    private static final Set<String> DISQUALIFIED_TECH_LANGUAGES = Set.of(
            "java", "javascript", "typescript", "python", "c", "c++", "c#", "ruby",
            "php", "swift", "kotlin", "go", "golang", "rust", "html", "css", "sql",
            "bash", "shell", "powershell", "perl", "scala", "dart", "r", "matlab"
    );

    private static final Pattern MODALITY_PATTERN = Pattern.compile(
            "\\b(Reading|Writing|Speaking|Listening)\\s*[:=-]\\s*([A-Za-z]+)\\b",
            Pattern.CASE_INSENSITIVE
    );

    public List<ExtractedLanguageRecord> extractLanguages(String fullText, List<RecognizedSection> sections) {
        List<ExtractedLanguageRecord> results = new ArrayList<>();

        // 1. Try to extract from recognized LANGUAGES sections
        List<RecognizedSection> langSections = findLanguageSections(sections);
        if (!langSections.isEmpty()) {
            for (RecognizedSection s : langSections) {
                results.addAll(parseLanguageSection(s.getContent(), s.getOriginalHeading()));
            }
        }

        // 2. Fallback to scanning whole text if no section recognized
        if (results.isEmpty() && fullText != null && !fullText.isBlank()) {
            results.addAll(scanWholeTextForLanguages(fullText));
        }

        return deduplicate(results);
    }

    private List<RecognizedSection> findLanguageSections(List<RecognizedSection> sections) {
        if (sections == null || sections.isEmpty()) return Collections.emptyList();
        List<RecognizedSection> found = new ArrayList<>();
        for (RecognizedSection s : sections) {
            if (s.getSectionType() == SectionType.LANGUAGES) {
                found.add(s);
            }
        }
        return found;
    }

    private List<ExtractedLanguageRecord> parseLanguageSection(String content, String headingName) {
        if (content == null || content.isBlank()) return Collections.emptyList();

        List<ExtractedLanguageRecord> records = new ArrayList<>();
        String[] lines = content.split("\\r?\\n");

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;

            // Split line if multiple languages listed on same line (e.g. "English (Fluent), Spanish (Native), French")
            String[] tokens = line.split("[,;•|/]");
            for (String token : tokens) {
                ExtractedLanguageRecord rec = parseLanguageToken(token.trim(), headingName);
                if (rec != null) {
                    records.add(rec);
                }
            }
        }

        return records;
    }

    private ExtractedLanguageRecord parseLanguageToken(String token, String sectionName) {
        if (token == null || token.isBlank()) return null;

        String clean = token.replaceFirst("^[•\\-*▪▫–—\\s]*\\s*|^\\d+\\.\\s*", "").trim();
        String lower = clean.toLowerCase(Locale.ROOT);

        // Check if token is a disqualified programming language
        for (String tech : DISQUALIFIED_TECH_LANGUAGES) {
            if (Pattern.compile("\\b" + Pattern.quote(tech) + "\\b", Pattern.CASE_INSENSITIVE).matcher(clean).find()) {
                return null; // Ignore programming languages
            }
        }

        // Search for known human language
        String detectedLang = null;
        for (Map.Entry<String, String> entry : CANONICAL_LANGUAGES.entrySet()) {
            if (Pattern.compile("\\b" + Pattern.quote(entry.getKey()) + "\\b", Pattern.CASE_INSENSITIVE).matcher(clean).find()) {
                detectedLang = entry.getValue();
                break;
            }
        }

        if (detectedLang == null) {
            return null; // Not a recognized natural human language
        }

        // Extract proficiency and modalities
        LanguageProficiency proficiency = LanguageProficiency.UNSPECIFIED;
        String rawProficiency = null;
        boolean isNative = false;
        List<String> warnings = new ArrayList<>();

        if (lower.contains("native") || lower.contains("mother tongue") || lower.contains("first language")) {
            proficiency = LanguageProficiency.NATIVE;
            rawProficiency = "Native";
            isNative = true;
        } else if (lower.contains("professional") || lower.contains("working")) {
            proficiency = LanguageProficiency.PROFESSIONAL_WORKING;
            rawProficiency = extractParenthetical(clean, "Professional Working");
        } else if (lower.contains("fluent") || lower.contains("bilingual") || lower.contains("c2") || lower.contains("c1")) {
            proficiency = LanguageProficiency.FLUENT;
            rawProficiency = extractParenthetical(clean, "Fluent");
        } else if (lower.contains("conversational") || lower.contains("intermediate") || lower.contains("b2") || lower.contains("b1")) {
            proficiency = LanguageProficiency.INTERMEDIATE;
            rawProficiency = extractParenthetical(clean, "Intermediate");
        } else if (lower.contains("basic") || lower.contains("elementary") || lower.contains("beginner") || lower.contains("a2") || lower.contains("a1")) {
            proficiency = LanguageProficiency.ELEMENTARY;
            rawProficiency = extractParenthetical(clean, "Basic");
        } else {
            warnings.add("Proficiency level not specified for " + detectedLang);
        }

        // Modalities
        String reading = null;
        String writing = null;
        String speaking = null;
        String listening = null;

        Matcher modMatcher1 = Pattern.compile(
                "\\b(Reading|Writing|Speaking|Listening)\\s*[:=-]?\\s*(Native|Fluent|Proficient|Intermediate|Conversational|Basic|Elementary|Advanced)\\b",
                Pattern.CASE_INSENSITIVE
        ).matcher(clean);
        while (modMatcher1.find()) {
            String modality = modMatcher1.group(1).toLowerCase(Locale.ROOT);
            String level = modMatcher1.group(2).trim();
            switch (modality) {
                case "reading" -> reading = level;
                case "writing" -> writing = level;
                case "speaking" -> speaking = level;
                case "listening" -> listening = level;
            }
        }

        Matcher modMatcher2 = Pattern.compile(
                "\\b(Native|Fluent|Proficient|Intermediate|Conversational|Basic|Elementary|Advanced)\\s+(Reading|Writing|Speaking|Listening)(?:\\s*(?:&|and)\\s*(Reading|Writing|Speaking|Listening))?\\b",
                Pattern.CASE_INSENSITIVE
        ).matcher(clean);
        while (modMatcher2.find()) {
            String level = modMatcher2.group(1).trim();
            String mod1 = modMatcher2.group(2).toLowerCase(Locale.ROOT);
            String mod2 = modMatcher2.group(3) != null ? modMatcher2.group(3).toLowerCase(Locale.ROOT) : null;
            if (mod1 != null) {
                switch (mod1) {
                    case "reading" -> reading = level;
                    case "writing" -> writing = level;
                    case "speaking" -> speaking = level;
                    case "listening" -> listening = level;
                }
            }
            if (mod2 != null) {
                switch (mod2) {
                    case "reading" -> reading = level;
                    case "writing" -> writing = level;
                    case "speaking" -> speaking = level;
                    case "listening" -> listening = level;
                }
            }
        }

        return ExtractedLanguageRecord.builder()
                .language(detectedLang)
                .proficiency(proficiency)
                .rawProficiency(rawProficiency)
                .readingProficiency(reading)
                .writingProficiency(writing)
                .speakingProficiency(speaking)
                .listeningProficiency(listening)
                .isNative(isNative)
                .sourceSection(sectionName != null ? sectionName : "LANGUAGES")
                .warnings(warnings)
                .build();
    }

    private String extractParenthetical(String text, String fallback) {
        Matcher m = Pattern.compile("\\(([^)]+)\\)").matcher(text);
        if (m.find()) {
            return m.group(1).trim();
        }
        return fallback;
    }

    private List<ExtractedLanguageRecord> deduplicate(List<ExtractedLanguageRecord> records) {
        Map<String, ExtractedLanguageRecord> map = new LinkedHashMap<>();
        for (ExtractedLanguageRecord r : records) {
            if (!map.containsKey(r.getLanguage())) {
                map.put(r.getLanguage(), r);
            } else {
                // If existing has unspecified proficiency and new one has specified, update
                ExtractedLanguageRecord existing = map.get(r.getLanguage());
                if (existing.getProficiency() == LanguageProficiency.UNSPECIFIED && r.getProficiency() != LanguageProficiency.UNSPECIFIED) {
                    map.put(r.getLanguage(), r);
                }
            }
        }
        return new ArrayList<>(map.values());
    }

    private List<ExtractedLanguageRecord> scanWholeTextForLanguages(String text) {
        List<ExtractedLanguageRecord> results = new ArrayList<>();
        String[] lines = text.split("\\r?\\n");
        boolean inSection = false;
        List<String> langLines = new ArrayList<>();

        for (String line : lines) {
            String trimmed = line.trim();
            String upper = trimmed.toUpperCase(Locale.ROOT);

            if (upper.equals("LANGUAGES") || upper.equals("LANGUAGES KNOWN") || upper.equals("LANGUAGE SKILLS") || upper.equals("LANGUAGE PROFICIENCY")) {
                inSection = true;
                continue;
            }

            if (inSection) {
                if (upper.equals("EXPERIENCE") || upper.equals("EDUCATION") || upper.equals("SKILLS") || upper.equals("CERTIFICATIONS") || upper.equals("PROJECTS")) {
                    break;
                }
                langLines.add(trimmed);
            }
        }

        if (!langLines.isEmpty()) {
            results.addAll(parseLanguageSection(String.join("\n", langLines), "LANGUAGES (FALLBACK)"));
        }

        return results;
    }
}

