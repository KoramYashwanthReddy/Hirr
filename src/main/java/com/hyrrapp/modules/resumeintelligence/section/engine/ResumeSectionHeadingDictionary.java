package com.hyrrapp.modules.resumeintelligence.section.engine;

import com.hyrrapp.modules.resumeintelligence.section.enums.HeadingMatchType;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Controlled, deterministic dictionary mapping normalized heading candidates
 * to canonical SectionTypes with strict false-positive prevention heuristics.
 */
@Component
public class ResumeSectionHeadingDictionary {

    private static final Map<String, SectionType> HEADING_MAP = new HashMap<>();

    private static final Pattern PREFIX_STRIPPER = Pattern.compile(
            "^(?:#{1,6}\\s*|\\d+[.)]\\s*|[A-Z][.)]\\s*|[•*+\\-]\\s*)"
    );

    private static final Pattern TERMINAL_PUNCTUATION = Pattern.compile(
            "[.?!;]$"
    );

    private static final Pattern FALSE_POSITIVE_START = Pattern.compile(
            "^(?:i\\s+|we\\s+|my\\s+|our\\s+|this\\s+|the\\s+following|as\\s+a|with\\s+|responsible\\s+for|developed|engineered|designed|managed|built|created)\\b",
            Pattern.CASE_INSENSITIVE
    );

    static {
        // CONTACT
        register(SectionType.CONTACT,
                "contact", "contact information", "contact info", "contact details",
                "personal information", "personal info", "personal details",
                "how to reach me", "get in touch", "contact & personal info");

        // SUMMARY
        register(SectionType.SUMMARY,
                "summary", "professional summary", "executive summary", "profile",
                "professional profile", "career summary", "about me", "personal profile",
                "biography", "bio", "overview", "summary of qualifications",
                "qualifications summary", "career profile", "candidate profile");

        // OBJECTIVE
        register(SectionType.OBJECTIVE,
                "objective", "career objective", "job objective", "professional objective",
                "employment objective", "statement of purpose");

        // SKILLS
        register(SectionType.SKILLS,
                "skills", "technical skills", "core competencies", "key skills",
                "competencies", "skills & competencies", "technologies", "tech stack",
                "tools & technologies", "technical proficiencies", "proficiencies",
                "areas of expertise", "expertise", "specializations", "technical expertise",
                "hard skills", "programming languages", "frameworks & libraries",
                "skills summary", "core skills", "it skills", "computer skills", "additional skills");

        // EXPERIENCE
        register(SectionType.EXPERIENCE,
                "experience", "work experience", "professional experience",
                "employment history", "work history", "career history",
                "employment", "professional background", "relevant experience",
                "work background", "career experience", "relevant work experience",
                "work journey", "industry experience", "internship experience",
                "internships", "professional appointments", "previous experience", "prior experience");

        // EDUCATION
        register(SectionType.EDUCATION,
                "education", "educational background", "academic background",
                "academic history", "qualifications", "academic qualifications",
                "education and credentials", "studies", "degrees",
                "formal education", "academic record", "higher education");

        // CERTIFICATIONS
        register(SectionType.CERTIFICATIONS,
                "certifications", "licenses", "licenses & certifications",
                "certifications & licenses", "certificates", "credentials",
                "professional certifications", "accreditations", "courses & certifications");

        // PROJECTS
        register(SectionType.PROJECTS,
                "projects", "key projects", "personal projects", "academic projects",
                "side projects", "selected projects", "technical projects",
                "portfolio projects", "notable projects", "open source projects",
                "software projects", "selected software projects", "software engineering projects",
                "featured projects", "major projects", "recent projects", "relevant projects",
                "independent projects", "capstone projects", "course projects", "coursework projects",
                "engineering projects", "development projects", "systems projects", "hands-on projects",
                "project work", "project experience", "projects & experience", "projects and experience",
                "project portfolio", "projects portfolio", "key technical projects", "selected technical projects",
                "key software projects", "live projects", "client projects", "freelance projects");

        // LANGUAGES
        register(SectionType.LANGUAGES,
                "languages", "language proficiency", "language skills",
                "spoken languages", "languages known");

        // ACHIEVEMENTS
        register(SectionType.ACHIEVEMENTS,
                "achievements", "key achievements", "accomplishments",
                "key accomplishments", "career achievements", "milestones");

        // AWARDS
        register(SectionType.AWARDS,
                "awards", "honors", "awards & honors", "honors & awards",
                "honors and awards", "recognitions", "accolades", "distinctions");

        // PUBLICATIONS
        register(SectionType.PUBLICATIONS,
                "publications", "research", "research & publications",
                "papers", "patents", "selected publications", "white papers",
                "presentations", "talks & publications");

        // VOLUNTEER
        register(SectionType.VOLUNTEER,
                "volunteer", "volunteer experience", "volunteering",
                "community service", "volunteer work", "social service");

        // MEMBERSHIPS
        register(SectionType.MEMBERSHIPS,
                "memberships", "professional memberships", "affiliations",
                "professional affiliations", "associations");

        // REFERENCES
        register(SectionType.REFERENCES,
                "references", "professional references", "references available upon request");

        // ADDITIONAL
        register(SectionType.ADDITIONAL,
                "additional information", "interests", "hobbies", "activities",
                "extracurricular activities", "other", "other interests", "personal interests");
    }

    private static void register(SectionType type, String... synonyms) {
        for (String synonym : synonyms) {
            HEADING_MAP.put(synonym.toLowerCase(Locale.ROOT), type);
        }
    }

    public static class HeadingEvaluation {
        private final boolean isHeading;
        private final SectionType sectionType;
        private final String normalizedHeading;
        private final HeadingMatchType matchType;
        private final String matchReason;

        public HeadingEvaluation(boolean isHeading, SectionType sectionType, String normalizedHeading,
                                 HeadingMatchType matchType, String matchReason) {
            this.isHeading = isHeading;
            this.sectionType = sectionType;
            this.normalizedHeading = normalizedHeading;
            this.matchType = matchType;
            this.matchReason = matchReason;
        }

        public boolean isHeading() {
            return isHeading;
        }

        public SectionType getSectionType() {
            return sectionType;
        }

        public String getNormalizedHeading() {
            return normalizedHeading;
        }

        public HeadingMatchType getMatchType() {
            return matchType;
        }

        public String getMatchReason() {
            return matchReason;
        }

        public static HeadingEvaluation notHeading() {
            return new HeadingEvaluation(false, null, null, null, null);
        }
    }

    /**
     * Evaluates a line candidate against deterministic heading rules and the dictionary.
     *
     * @param rawLine original candidate line
     * @return HeadingEvaluation with classification result and match evidence
     */
    public HeadingEvaluation evaluateHeading(String rawLine) {
        if (rawLine == null) return HeadingEvaluation.notHeading();

        String trimmed = rawLine.trim();
        if (trimmed.length() < 3 || trimmed.length() > 60) {
            return HeadingEvaluation.notHeading();
        }

        // False positive prevention: cannot end with terminal sentence punctuation (., ?, !, ;)
        if (TERMINAL_PUNCTUATION.matcher(trimmed).find()) {
            return HeadingEvaluation.notHeading();
        }

        // False positive prevention: cannot start with conversational prose pronouns or action verbs
        if (FALSE_POSITIVE_START.matcher(trimmed).find()) {
            return HeadingEvaluation.notHeading();
        }

        // False positive prevention: line cannot have too many words (headings are concise, <= 6 words)
        String[] words = trimmed.split("\\s+");
        if (words.length > 6) {
            return HeadingEvaluation.notHeading();
        }

        // Strip leading markdown (#, ##) or numbers (1., A.) or bullets (•, -)
        String cleanCandidate = PREFIX_STRIPPER.matcher(trimmed).replaceFirst("").trim();

        // Check if colon terminated
        boolean hasTrailingColon = cleanCandidate.endsWith(":");
        if (hasTrailingColon) {
            cleanCandidate = cleanCandidate.substring(0, cleanCandidate.length() - 1).trim();
        }

        String normalizedKey = cleanCandidate.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9&/\\s-]", "")
                .replaceAll("\\s+", " ")
                .trim();

        if (normalizedKey.isEmpty()) {
            return HeadingEvaluation.notHeading();
        }

        if (HEADING_MAP.containsKey(normalizedKey)) {
            SectionType type = HEADING_MAP.get(normalizedKey);
            HeadingMatchType matchType;
            if (hasTrailingColon) {
                matchType = HeadingMatchType.COLON_TERMINATED;
            } else if (trimmed.startsWith("#") || Character.isDigit(trimmed.charAt(0))) {
                matchType = HeadingMatchType.PREFIXED_PATTERN;
            } else if (normalizedKey.equalsIgnoreCase(type.name())) {
                matchType = HeadingMatchType.EXACT_DICTIONARY;
            } else {
                matchType = HeadingMatchType.SYNONYM_DICTIONARY;
            }

            return new HeadingEvaluation(
                    true,
                    type,
                    normalizedKey,
                    matchType,
                    "Matched approved dictionary entry: '" + normalizedKey + "' -> " + type.name()
            );
        }

        // Fallback rule for variations of project headings (e.g. "software projects", "selected software projects")
        if (!normalizedKey.contains("management") && !normalizedKey.contains("manager") && !normalizedKey.contains("lead") && !normalizedKey.contains("skills")) {
            if (normalizedKey.equals("projects") || normalizedKey.endsWith(" projects") || normalizedKey.endsWith(" project")
                    || (normalizedKey.contains("project") && words.length <= 4)) {
                return new HeadingEvaluation(
                        true,
                        SectionType.PROJECTS,
                        normalizedKey,
                        HeadingMatchType.SYNONYM_DICTIONARY,
                        "Matched projects heading rule: '" + normalizedKey + "' -> PROJECTS"
                );
            }
        }

        return HeadingEvaluation.notHeading();
    }
}

