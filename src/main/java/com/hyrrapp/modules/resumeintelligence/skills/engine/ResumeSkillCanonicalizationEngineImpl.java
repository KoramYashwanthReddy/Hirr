package com.hyrrapp.modules.resumeintelligence.skills.engine;

import com.hyrrapp.modules.jobs.taxonomy.entity.SkillAlias;
import com.hyrrapp.modules.jobs.taxonomy.repository.SkillAliasRepository;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedProjectRecord;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedQualificationsProfile;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import com.hyrrapp.modules.resumeintelligence.skills.dto.CanonicalSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.entity.SkillReviewItemEntity;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillCanonicalizationStatus;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillMatchMethod;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillMatchStatus;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewStatus;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewType;
import com.hyrrapp.modules.resumeintelligence.skills.model.AmbiguousSkillMatch;
import com.hyrrapp.modules.resumeintelligence.skills.model.CanonicalSkillMatch;
import com.hyrrapp.modules.resumeintelligence.skills.model.ResumeSkillCanonicalizationProfile;
import com.hyrrapp.modules.resumeintelligence.skills.model.UnrecognizedSkillTerm;
import com.hyrrapp.modules.resumeintelligence.skills.repository.SkillReviewItemRepository;
import com.hyrrapp.modules.search.suggestion.CanonicalSkillDictionary;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Production-grade deterministic rule-based engine for skill extraction,
 * canonicalization, alias resolution, homonym protection, and ambiguity management.
 * Strictly Zero-AI, Zero-LLM, Zero-SSRF.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class ResumeSkillCanonicalizationEngineImpl implements ResumeSkillCanonicalizationEngine {

    private final SkillRepository skillRepository;
    private final SkillAliasRepository skillAliasRepository;
    private final CanonicalSkillDictionary skillDictionary;
    private final SkillReviewItemRepository reviewItemRepository;

    private static final Pattern DELIMITER_PATTERN = Pattern.compile("[,;|•·▪▫–—\n\r\t]+");

    private static final Pattern CATEGORY_LABEL_PATTERN = Pattern.compile(
            "^(?:Skills|Technical\\s+Skills|Core\\s+Competencies|Competencies|Technologies|Tools\\s*&\\s*Technologies|Core|Languages|Programming\\s+Languages|Frontend|Front-End|Backend|Back-End|Frameworks|Libraries|Databases|Data\\s+Stores|Cloud(?:\\s*&|\\s*/)?\\s*DevOps|DevOps|Tools|Developer\\s+Tools|Testing|Quality\\s+Assurance|Operating\\s+Systems|Platforms|Methodologies|Other(?:\\s+Skills)?)\\s*[:=-]\\s*(.*)$",
            Pattern.CASE_INSENSITIVE
    );

    // Stop words to filter out non-skill tokens extracted from noisy lists
    private static final Set<String> STOP_WORDS = Set.of(
            "and", "or", "in", "with", "using", "various", "etc", "such", "as", "all", "other",
            "including", "experienced", "proficient", "familiar", "knowledge", "working", "strong",
            "intermediate", "advanced", "expert", "beginner", "years", "level", "hands-on", "solid",
            "skills", "skill", "technologies", "technology", "tools", "competencies", "core"
    );

    // Explicit ambiguous terms mapping to candidate canonical skills
    private static final Map<String, List<String>> KNOWN_AMBIGUOUS_TERMS = Map.of(
            "es", List.of("Elasticsearch", "ECMAScript", "JavaScript"),
            "tf", List.of("Terraform", "TensorFlow", "Machine Learning"),
            "net", List.of(".NET", "C#"),
            "rest", List.of("REST APIs", "Microservices"),
            "ui", List.of("Frontend & Design", "React", "Angular"),
            "cloud", List.of("AWS", "Google Cloud Platform", "Microsoft Azure")
    );

    @Override
    public ResumeSkillCanonicalizationProfile canonicalizeSkills(
            String fullText,
            List<RecognizedSection> sections,
            ExtractedQualificationsProfile qualifications,
            Long documentId,
            Long resumeVersionId,
            Long candidateId) {

        long startTime = System.currentTimeMillis();
        List<String> warnings = new ArrayList<>();

        Map<Long, CanonicalSkillMatch> canonicalMap = new LinkedHashMap<>();
        Map<String, AmbiguousSkillMatch> ambiguousMap = new LinkedHashMap<>();
        Map<String, UnrecognizedSkillTerm> unrecognizedMap = new LinkedHashMap<>();

        // 1. Extract from Explicit SKILLS sections
        List<RecognizedSection> skillSections = findSkillSections(sections);
        for (RecognizedSection sec : skillSections) {
            processSkillSectionContent(sec.getContent(), sec.getOriginalHeading(), sec.getStartLine(),
                    canonicalMap, ambiguousMap, unrecognizedMap);
        }

        // 2. Ingest explicitly extracted Project technologies from Module 09
        if (qualifications != null && qualifications.getProjects() != null) {
            for (ExtractedProjectRecord project : qualifications.getProjects()) {
                if (project.getTechnologies() != null) {
                    for (String tech : project.getTechnologies()) {
                        processRawToken(tech, "PROJECTS", project.getStartLine(),
                                canonicalMap, ambiguousMap, unrecognizedMap);
                    }
                }
            }
        }

        // 3. Fallback: If no skills detected yet, scan whole text for dedicated skill subheadings
        if (canonicalMap.isEmpty() && fullText != null && !fullText.isBlank()) {
            scanWholeTextForSkills(fullText, canonicalMap, ambiguousMap, unrecognizedMap);
        }

        if (canonicalMap.isEmpty()) {
            warnings.add("No canonical skills could be deterministically recognized from resume content");
        }

        // Persist review items asynchronously / safely for ambiguous and unrecognized terms
        persistReviewItems(ambiguousMap.values(), unrecognizedMap.values(), documentId, candidateId);

        long duration = System.currentTimeMillis() - startTime;
        SkillCanonicalizationStatus status = canonicalMap.isEmpty()
                ? (unrecognizedMap.isEmpty() ? SkillCanonicalizationStatus.COMPLETED_WITH_WARNINGS : SkillCanonicalizationStatus.COMPLETED_WITH_WARNINGS)
                : (ambiguousMap.isEmpty() && unrecognizedMap.isEmpty() ? SkillCanonicalizationStatus.COMPLETED : SkillCanonicalizationStatus.COMPLETED_WITH_WARNINGS);

        log.info("Canonicalized skills for resume document [{}] version [{}]: {} canonical, {} ambiguous, {} unrecognized in {}ms",
                documentId, resumeVersionId, canonicalMap.size(), ambiguousMap.size(), unrecognizedMap.size(), duration);

        return ResumeSkillCanonicalizationProfile.builder()
                .resumeVersionId(resumeVersionId)
                .documentId(documentId)
                .candidateId(candidateId)
                .status(status)
                .canonicalSkills(new ArrayList<>(canonicalMap.values()))
                .ambiguousSkills(new ArrayList<>(ambiguousMap.values()))
                .unrecognizedSkills(new ArrayList<>(unrecognizedMap.values()))
                .warnings(warnings)
                .durationMs(duration)
                .extractedAt(LocalDateTime.now())
                .build();
    }

    private List<RecognizedSection> findSkillSections(List<RecognizedSection> sections) {
        if (sections == null || sections.isEmpty()) return Collections.emptyList();
        List<RecognizedSection> matched = new ArrayList<>();
        for (RecognizedSection s : sections) {
            if (s.getSectionType() == SectionType.SKILLS) {
                matched.add(s);
            }
        }
        return matched;
    }

    private void processSkillSectionContent(
            String content,
            String sectionHeading,
            int startLine,
            Map<Long, CanonicalSkillMatch> canonicalMap,
            Map<String, AmbiguousSkillMatch> ambiguousMap,
            Map<String, UnrecognizedSkillTerm> unrecognizedMap) {

        if (content == null || content.isBlank()) return;

        String[] lines = content.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;

            // Check if line is categorized: e.g. "Languages: Java, Python, Go"
            Matcher catMatcher = CATEGORY_LABEL_PATTERN.matcher(line);
            String tokensLine = line;
            String categoryContext = null;

            if (catMatcher.matches()) {
                tokensLine = catMatcher.group(1).trim();
                categoryContext = line.substring(0, line.indexOf(':')).trim();
            }

            // Split tokens by delimiters
            String[] tokens = DELIMITER_PATTERN.split(tokensLine);
            for (String t : tokens) {
                processRawToken(t, sectionHeading != null ? sectionHeading : "SKILLS", startLine + i,
                        canonicalMap, ambiguousMap, unrecognizedMap);
            }
        }
    }

    private void scanWholeTextForSkills(
            String fullText,
            Map<Long, CanonicalSkillMatch> canonicalMap,
            Map<String, AmbiguousSkillMatch> ambiguousMap,
            Map<String, UnrecognizedSkillTerm> unrecognizedMap) {

        String[] lines = fullText.split("\\r?\\n");
        boolean inSkills = false;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            String upper = line.toUpperCase(Locale.ROOT);

            if (upper.equals("SKILLS") || upper.equals("TECHNICAL SKILLS") || upper.equals("CORE COMPETENCIES")
                    || upper.equals("TECHNOLOGIES") || upper.equals("KEY SKILLS") || upper.equals("TECH STACK")) {
                inSkills = true;
                continue;
            }

            if (inSkills) {
                if (upper.equals("EXPERIENCE") || upper.equals("EDUCATION") || upper.equals("PROJECTS")
                        || upper.equals("CERTIFICATIONS") || upper.equals("LANGUAGES") || upper.equals("PUBLICATIONS")) {
                    break;
                }
                processSkillSectionContent(line, "SKILLS (FALLBACK)", i + 1,
                        canonicalMap, ambiguousMap, unrecognizedMap);
            }
        }
    }

    private void processRawToken(
            String rawToken,
            String sourceSection,
            int lineNo,
            Map<Long, CanonicalSkillMatch> canonicalMap,
            Map<String, AmbiguousSkillMatch> ambiguousMap,
            Map<String, UnrecognizedSkillTerm> unrecognizedMap) {

        if (rawToken == null) return;
        String cleanToken = cleanToken(rawToken);
        if (cleanToken.isEmpty() || STOP_WORDS.contains(cleanToken.toLowerCase(Locale.ROOT))) {
            return;
        }

        String normToken = cleanToken.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");

        // Check if explicitly ambiguous
        if (KNOWN_AMBIGUOUS_TERMS.containsKey(normToken)) {
            List<String> candidateNames = KNOWN_AMBIGUOUS_TERMS.get(normToken);
            List<CanonicalSkillMatch> candidates = new ArrayList<>();
            for (String cn : candidateNames) {
                Optional<Skill> sOpt = skillRepository.findByNameIgnoreCase(cn);
                Long sId = sOpt.map(Skill::getId).orElse((long) Math.abs(cn.hashCode()));
                String sName = sOpt.map(Skill::getName).orElse(cn);
                String sCat = sOpt.map(Skill::getCategory).orElse("Software Engineering");

                candidates.add(CanonicalSkillMatch.builder()
                        .canonicalSkillId(sId)
                        .canonicalName(sName)
                        .originalTerm(cleanToken)
                        .category(sCat)
                        .matchMethod(SkillMatchMethod.AMBIGUOUS)
                        .matchStatus(SkillMatchStatus.AMBIGUOUS)
                        .confidenceScore(0.50)
                        .sourceSection(sourceSection)
                        .sourceLine(lineNo)
                        .requiresConfirmation(true)
                        .build());
            }
            ambiguousMap.put(normToken, AmbiguousSkillMatch.builder()
                    .originalTerm(cleanToken)
                    .normalizedTerm(normToken)
                    .sourceSection(sourceSection)
                    .sourceLine(lineNo)
                    .reason("Term '" + cleanToken + "' maps to multiple candidate skills without deterministic disambiguation context")
                    .candidateMatches(candidates)
                    .build());
            return;
        }

        // 1. Direct Canonical Name Match (exact case-insensitive)
        Optional<Skill> directMatch = skillRepository.findByNameIgnoreCase(cleanToken);
        if (directMatch.isPresent() && Boolean.TRUE.equals(directMatch.get().getIsActive())) {
            Skill s = directMatch.get();
            canonicalMap.put(s.getId(), CanonicalSkillMatch.builder()
                    .canonicalSkillId(s.getId())
                    .canonicalName(s.getName())
                    .originalTerm(cleanToken)
                    .category(s.getCategory())
                    .matchMethod(SkillMatchMethod.EXACT_CANONICAL)
                    .matchStatus(SkillMatchStatus.CONFIRMED)
                    .confidenceScore(1.00)
                    .sourceSection(sourceSection)
                    .sourceLine(lineNo)
                    .requiresConfirmation(false)
                    .build());
            return;
        }

        // 2. Direct Alias Match
        Optional<SkillAlias> aliasMatch = skillAliasRepository.findByNormalizedAlias(normToken);
        if (aliasMatch.isPresent() && Boolean.TRUE.equals(aliasMatch.get().getIsActive())) {
            Optional<Skill> canonicalFromAlias = skillRepository.findById(aliasMatch.get().getSkillId());
            if (canonicalFromAlias.isPresent() && Boolean.TRUE.equals(canonicalFromAlias.get().getIsActive())) {
                Skill s = canonicalFromAlias.get();
                canonicalMap.put(s.getId(), CanonicalSkillMatch.builder()
                        .canonicalSkillId(s.getId())
                        .canonicalName(s.getName())
                        .originalTerm(cleanToken)
                        .category(s.getCategory())
                        .matchMethod(SkillMatchMethod.EXACT_ALIAS)
                        .matchStatus(SkillMatchStatus.CONFIRMED)
                        .confidenceScore(0.95)
                        .sourceSection(sourceSection)
                        .sourceLine(lineNo)
                        .requiresConfirmation(false)
                        .build());
                return;
            }
        }

        // 3. Approved Deterministic Normalization Rules
        String ruleNormalized = applyDeterministicNormalizationRules(cleanToken);
        if (ruleNormalized != null && !ruleNormalized.equalsIgnoreCase(cleanToken)) {
            Optional<Skill> ruleSkill = skillRepository.findByNameIgnoreCase(ruleNormalized);
            if (ruleSkill.isPresent() && Boolean.TRUE.equals(ruleSkill.get().getIsActive())) {
                Skill s = ruleSkill.get();
                canonicalMap.put(s.getId(), CanonicalSkillMatch.builder()
                        .canonicalSkillId(s.getId())
                        .canonicalName(s.getName())
                        .originalTerm(cleanToken)
                        .category(s.getCategory())
                        .matchMethod(SkillMatchMethod.NORMALIZED_RULE)
                        .matchStatus(SkillMatchStatus.CONFIRMED)
                        .confidenceScore(0.90)
                        .sourceSection(sourceSection)
                        .sourceLine(lineNo)
                        .requiresConfirmation(false)
                        .build());
                return;
            }

            // Also test alias for the rule-normalized term
            String normRule = ruleNormalized.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
            Optional<SkillAlias> ruleAlias = skillAliasRepository.findByNormalizedAlias(normRule);
            if (ruleAlias.isPresent() && Boolean.TRUE.equals(ruleAlias.get().getIsActive())) {
                Optional<Skill> sOpt = skillRepository.findById(ruleAlias.get().getSkillId());
                if (sOpt.isPresent() && Boolean.TRUE.equals(sOpt.get().getIsActive())) {
                    Skill s = sOpt.get();
                    canonicalMap.put(s.getId(), CanonicalSkillMatch.builder()
                            .canonicalSkillId(s.getId())
                            .canonicalName(s.getName())
                            .originalTerm(cleanToken)
                            .category(s.getCategory())
                            .matchMethod(SkillMatchMethod.NORMALIZED_RULE)
                            .matchStatus(SkillMatchStatus.CONFIRMED)
                            .confidenceScore(0.88)
                            .sourceSection(sourceSection)
                            .sourceLine(lineNo)
                            .requiresConfirmation(false)
                            .build());
                    return;
                }
            }
        }

        // 4. In-Memory Canonical Dictionary Verification
        if (skillDictionary != null) {
            for (CanonicalSkillDictionary.CanonicalSkill cs : skillDictionary.getAllSkills()) {
                if (cs.name().equalsIgnoreCase(cleanToken)) {
                    resolveOrRecordDictionaryMatch(cs, cleanToken, SkillMatchMethod.EXACT_CANONICAL, sourceSection, lineNo, canonicalMap);
                    return;
                }
                for (String syn : cs.synonyms()) {
                    if (syn.equalsIgnoreCase(cleanToken) || syn.equalsIgnoreCase(normToken)) {
                        resolveOrRecordDictionaryMatch(cs, cleanToken, SkillMatchMethod.EXACT_ALIAS, sourceSection, lineNo, canonicalMap);
                        return;
                    }
                }
            }

            // Check if ruleNormalized matches canonical dictionary
            if (ruleNormalized != null && !ruleNormalized.equalsIgnoreCase(cleanToken)) {
                for (CanonicalSkillDictionary.CanonicalSkill cs : skillDictionary.getAllSkills()) {
                    if (cs.name().equalsIgnoreCase(ruleNormalized)) {
                        resolveOrRecordDictionaryMatch(cs, cleanToken, SkillMatchMethod.NORMALIZED_RULE, sourceSection, lineNo, canonicalMap);
                        return;
                    }
                    for (String syn : cs.synonyms()) {
                        if (syn.equalsIgnoreCase(ruleNormalized)) {
                            resolveOrRecordDictionaryMatch(cs, cleanToken, SkillMatchMethod.NORMALIZED_RULE, sourceSection, lineNo, canonicalMap);
                            return;
                        }
                    }
                }
            }
        }

        // 5. Unrecognized Skill Term
        if (isValidSkillCandidate(cleanToken)) {
            UnrecognizedSkillTerm existing = unrecognizedMap.get(normToken);
            if (existing != null) {
                existing.setOccurrences(existing.getOccurrences() + 1);
            } else {
                unrecognizedMap.put(normToken, UnrecognizedSkillTerm.builder()
                        .originalTerm(cleanToken)
                        .normalizedTerm(normToken)
                        .sourceSection(sourceSection)
                        .sourceLine(lineNo)
                        .occurrences(1)
                        .notes("Extracted from " + sourceSection)
                        .build());
            }
        }
    }

    private void resolveOrRecordDictionaryMatch(
            CanonicalSkillDictionary.CanonicalSkill cs,
            String originalTerm,
            SkillMatchMethod method,
            String sourceSection,
            int lineNo,
            Map<Long, CanonicalSkillMatch> canonicalMap) {

        Optional<Skill> dbSkill = skillRepository.findByNameIgnoreCase(cs.name());
        Long skillId;
        String skillName;
        String category;

        if (dbSkill.isPresent()) {
            Skill s = dbSkill.get();
            if (Boolean.FALSE.equals(s.getIsActive()) || Boolean.TRUE.equals(s.getIsDeprecated())) {
                return; // Exclude inactive or deprecated
            }
            skillId = s.getId();
            skillName = s.getName();
            category = s.getCategory();
        } else {
            skillId = (long) Math.abs(cs.name().hashCode());
            skillName = cs.name();
            category = cs.category();
        }

        canonicalMap.put(skillId, CanonicalSkillMatch.builder()
                .canonicalSkillId(skillId)
                .canonicalName(skillName)
                .originalTerm(originalTerm)
                .category(category)
                .matchMethod(method)
                .matchStatus(SkillMatchStatus.CONFIRMED)
                .confidenceScore(method == SkillMatchMethod.EXACT_CANONICAL ? 1.00 : (method == SkillMatchMethod.EXACT_ALIAS ? 0.95 : 0.90))
                .sourceSection(sourceSection)
                .sourceLine(lineNo)
                .requiresConfirmation(false)
                .build());
    }

    /**
     * Applies approved, deterministic normalization rules while strictly preserving
     * homonym boundaries (e.g. C vs C++ vs C#, Java vs JavaScript, React vs React Native).
     */
    private String applyDeterministicNormalizationRules(String token) {
        String trimmed = token.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);

        // Version suffix normalization
        if (lower.matches("^java\\s*(?:8|11|17|21|22)$")) return "Java";
        if (lower.matches("^python\\s*(?:2|3)(?:\\.[0-9]+)?$")) return "Python";
        if (lower.matches("^angular\\s*(?:2\\+|[2-9]|1[0-9])$")) return "Angular";
        if (lower.matches("^ecmascript\\s*(?:5|6|20[0-9]{2})$")) return "JavaScript";
        if (lower.equals("core java")) return "Java";

        // DotJS and framework suffix normalization
        if (lower.equals("react.js") || lower.equals("reactjs")) return "React";
        if (lower.equals("node.js") || lower.equals("nodejs")) return "Node.js";
        if (lower.equals("vue.js") || lower.equals("vuejs")) return "Vue.js";
        if (lower.equals("next.js") || lower.equals("nextjs")) return "Next.js";
        if (lower.equals("express.js") || lower.equals("expressjs")) return "Express.js";

        // Framework and Cloud acronym normalization
        if (lower.equals("springboot") || lower.matches("^springboot\\s*(?:[1-3])?$") || lower.matches("^spring\\s*boot\\s*(?:[1-3])?$")) return "Spring Boot";
        if (lower.equals("postgres") || lower.equals("pgsql")) return "PostgreSQL";
        if (lower.equals("k8s")) return "Kubernetes";
        if (lower.equals("tf") && !KNOWN_AMBIGUOUS_TERMS.containsKey("tf")) return "Terraform";
        if (lower.equals("amazon web services")) return "AWS";
        if (lower.equals("google cloud") || lower.equals("google cloud platform")) return "Google Cloud Platform";
        if (lower.equals("azure") || lower.equals("microsoft azure")) return "Microsoft Azure";

        // Web standards
        if (lower.equals("html5")) return "HTML5";
        if (lower.equals("css3")) return "CSS3";

        return trimmed;
    }

    private String cleanToken(String token) {
        if (token == null) return "";
        String s = token.trim();
        // Remove surrounding brackets or quotes
        s = s.replaceAll("^[\"'`\\(\\[\\{]+|[\"'`\\)\\]\\}]+$", "").trim();
        // Remove trailing commas, semicolons, colons
        s = s.replaceAll("[,;:]+$", "").trim();
        // Remove bullet prefixes
        s = s.replaceFirst("^[•\\-*▪▫–—\\s]*\\s*|^\\d+\\.\\s*", "").trim();
        return s;
    }

    private boolean isValidSkillCandidate(String token) {
        if (token == null || token.length() < 2 || token.length() > 60) return false;
        // Must contain at least one letter
        if (!token.matches(".*[a-zA-Z].*")) return false;
        // Must not be a date or year range
        if (token.matches("^(?:19|20)\\d{2}(?:\\s*[-–—]\\s*(?:19|20)?\\d{2})?$")) return false;
        // Must not be an email or URL
        if (token.contains("@") || token.startsWith("http://") || token.startsWith("https://")) return false;
        return true;
    }

    private void persistReviewItems(
            Collection<AmbiguousSkillMatch> ambiguousMatches,
            Collection<UnrecognizedSkillTerm> unrecognizedTerms,
            Long documentId,
            Long candidateId) {

        try {
            for (AmbiguousSkillMatch amb : ambiguousMatches) {
                if (!reviewItemRepository.existsByNormalizedTermAndStatus(amb.getNormalizedTerm(), SkillReviewStatus.PENDING)) {
                    String suggestedIds = amb.getCandidateMatches().stream()
                            .map(c -> String.valueOf(c.getCanonicalSkillId()))
                            .collect(Collectors.joining(","));

                    reviewItemRepository.save(SkillReviewItemEntity.builder()
                            .term(amb.getOriginalTerm())
                            .normalizedTerm(amb.getNormalizedTerm())
                            .sourceType("RESUME_EXTRACTION")
                            .documentId(documentId)
                            .candidateId(candidateId)
                            .reviewType(SkillReviewType.AMBIGUOUS)
                            .suggestedSkillIds(suggestedIds)
                            .status(SkillReviewStatus.PENDING)
                            .build());
                }
            }

            for (UnrecognizedSkillTerm unrec : unrecognizedTerms) {
                if (!reviewItemRepository.existsByNormalizedTermAndStatus(unrec.getNormalizedTerm(), SkillReviewStatus.PENDING)) {
                    reviewItemRepository.save(SkillReviewItemEntity.builder()
                            .term(unrec.getOriginalTerm())
                            .normalizedTerm(unrec.getNormalizedTerm())
                            .sourceType("RESUME_EXTRACTION")
                            .documentId(documentId)
                            .candidateId(candidateId)
                            .reviewType(SkillReviewType.UNRECOGNIZED)
                            .status(SkillReviewStatus.PENDING)
                            .build());
                }
            }
        } catch (Exception e) {
            log.warn("Non-fatal: could not persist skill review items: {}", e.getMessage());
        }
    }
}

