package com.hyrrapp.modules.resumeintelligence.qualifications.engine;

import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedProjectRecord;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic rule-based extractor for academic, personal, or technical project records,
 * descriptions, explicit technology stacks, dates, and repository/demo URLs.
 */
@Component
public class ProjectExtractor {

    private static final Pattern REPO_URL_PATTERN = Pattern.compile(
            "\\b(https?://(?:www\\.)?(?:github\\.com|gitlab\\.com|bitbucket\\.org)/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern GENERIC_URL_PATTERN = Pattern.compile(
            "\\b(https?://[A-Za-z0-9_.-]+(?:\\.[a-zA-Z]{2,})+(?:/[^\\s,;\"'<>]+)?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern TECH_LABEL_PATTERN = Pattern.compile(
            "(?:Technologies|Technology|Tech\\s+Stack|Stack|Tools|Built\\s+with|Environment)\\s*[:=-]\\s*([^\n]+)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern PROJECT_DATE_PATTERN = Pattern.compile(
            "\\b((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\.?\\s*(?:19|20)\\d{2}|(?:19|20)\\d{2})\\s*(?:[-–—~]|\\bto\\b)\\s*((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\.?\\s*(?:19|20)\\d{2}|(?:19|20)\\d{2}|Present|Current|Ongoing)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Set<String> COMMON_TECH_TERMS = Set.of(
            "java", "spring boot", "spring", "python", "django", "fastapi", "flask",
            "javascript", "typescript", "react", "angular", "vue", "node.js", "nodejs",
            "express", "html", "css", "postgresql", "postgres", "mysql", "mongodb",
            "redis", "docker", "kubernetes", "k8s", "aws", "gcp", "azure", "kafka",
            "graphql", "rest api", "rest", "c++", "c#", ".net", "go", "golang", "rust"
    );

    public List<ExtractedProjectRecord> extractProjects(String fullText, List<RecognizedSection> sections) {
        List<ExtractedProjectRecord> results = new ArrayList<>();

        // 1. Try to extract from recognized PROJECTS sections
        List<RecognizedSection> projSections = findProjectSections(sections);
        if (!projSections.isEmpty()) {
            for (RecognizedSection s : projSections) {
                results.addAll(parseProjectSection(s.getContent(), s.getOriginalHeading(), s.getStartLine()));
            }
        }

        // 2. Fallback to scanning whole text if no section recognized
        if (results.isEmpty() && fullText != null && !fullText.isBlank()) {
            results.addAll(scanWholeTextForProjects(fullText));
        }

        return results;
    }

    private List<RecognizedSection> findProjectSections(List<RecognizedSection> sections) {
        if (sections == null || sections.isEmpty()) return Collections.emptyList();
        List<RecognizedSection> found = new ArrayList<>();
        for (RecognizedSection s : sections) {
            if (s.getSectionType() == SectionType.PROJECTS) {
                found.add(s);
            }
        }
        return found;
    }

    private List<ExtractedProjectRecord> parseProjectSection(String content, String headingName, int startLine) {
        if (content == null || content.isBlank()) return Collections.emptyList();

        List<ExtractedProjectRecord> records = new ArrayList<>();
        String[] lines = content.split("\\r?\\n");
        List<List<String>> blocks = segmentBlocks(lines);

        for (List<String> block : blocks) {
            ExtractedProjectRecord rec = parseBlock(block, headingName, startLine);
            if (rec != null) {
                records.add(rec);
            }
        }

        return records;
    }

    private List<List<String>> segmentBlocks(String[] lines) {
        List<List<String>> blocks = new ArrayList<>();
        List<String> current = new ArrayList<>();

        for (int i = 0; i < lines.length; i++) {
            String trimmed = lines[i].trim();
            if (trimmed.isEmpty()) {
                continue;
            }

            boolean isBullet = trimmed.startsWith("•") || trimmed.startsWith("-") || trimmed.startsWith("*") || trimmed.matches("^\\d+\\.\\s+.*");
            boolean isMetadataLine = trimmed.matches("^(?i)(?:Technologies|Tech|Stack|Tools|Code|Repository|Repo|Demo|URL|Link|Keywords|Skills|Environment)\\s*[:=-].*")
                    || trimmed.matches("^(?i)https?://.*");

            // A non-bullet line when current block already has bullets typically begins the next project (unless it is a metadata line or continuation)
            if (!isMetadataLine && !isBullet && !current.isEmpty() && containsBullets(current)) {
                char firstChar = trimmed.charAt(0);
                boolean isContinuation = Character.isLowerCase(firstChar)
                        || trimmed.startsWith(",") || trimmed.startsWith(";")
                        || trimmed.startsWith("and ") || trimmed.startsWith("or ")
                        || trimmed.startsWith("with ") || trimmed.startsWith("using ")
                        || trimmed.startsWith("for ") || trimmed.startsWith("to ");

                boolean nextIsTechOrBullet = false;
                if (i + 1 < lines.length) {
                    String nextTrimmed = lines[i + 1].trim();
                    if (nextTrimmed.matches("^(?i)(?:Technologies|Tech|Stack|Tools|Code|Repository|Repo|Demo|URL|Link|Keywords|Skills|Environment)\\s*[:=-].*")
                            || nextTrimmed.startsWith("•") || nextTrimmed.startsWith("-") || nextTrimmed.startsWith("*")) {
                        nextIsTechOrBullet = true;
                    }
                }

                if (!isContinuation && (nextIsTechOrBullet || trimmed.contains(" • ") || trimmed.contains(" | ") || trimmed.contains(" - ") || Character.isUpperCase(firstChar))) {
                    blocks.add(new ArrayList<>(current));
                    current.clear();
                }
            }

            current.add(trimmed);
        }

        if (!current.isEmpty()) {
            blocks.add(current);
        }

        return blocks;
    }

    private boolean containsBullets(List<String> block) {
        for (String l : block) {
            if (l.startsWith("•") || l.startsWith("-") || l.startsWith("*") || l.matches("^\\d+\\.\\s+.*")) {
                return true;
            }
        }
        return false;
    }

    private ExtractedProjectRecord parseBlock(List<String> block, String sectionName, int startLineOffset) {
        if (block.isEmpty()) return null;

        String fullBlockText = String.join("\n", block);
        String name = null;
        StringBuilder descBuilder = new StringBuilder();
        List<String> responsibilities = new ArrayList<>();
        List<String> technologies = new ArrayList<>();
        String repoUrl = null;
        String demoUrl = null;
        String startDate = null;
        String endDate = null;
        String rawDateText = null;
        String status = null;
        String roleOrTeam = null;
        List<String> warnings = new ArrayList<>();

        int headerLinesConsumed = 0;

        for (int i = 0; i < block.size(); i++) {
            String line = block.get(i).trim();
            if (line.isEmpty()) continue;

            // 1. Repo URL
            Matcher repoMatcher = REPO_URL_PATTERN.matcher(line);
            if (repoMatcher.find() && repoUrl == null) {
                repoUrl = repoMatcher.group(1).trim();
            }

            // 2. Demo or project URL
            Matcher genericUrlMatcher = GENERIC_URL_PATTERN.matcher(line);
            while (genericUrlMatcher.find()) {
                String u = genericUrlMatcher.group(1).trim();
                if (!u.equals(repoUrl) && demoUrl == null) {
                    demoUrl = u;
                }
            }

            // 3. Technologies explicitly listed via label (e.g. "Tech: Java, Spring Boot, React")
            Matcher techMatcher = TECH_LABEL_PATTERN.matcher(line);
            if (techMatcher.find()) {
                String techListStr = techMatcher.group(1).trim();
                String[] techTokens = techListStr.split("[,|;•]");
                for (String t : techTokens) {
                    String cleanT = t.trim();
                    if (!cleanT.isEmpty() && !technologies.contains(cleanT)) {
                        technologies.add(cleanT);
                    }
                }
                continue;
            }

            // 4. Dates
            Matcher dateMatcher = PROJECT_DATE_PATTERN.matcher(line);
            if (dateMatcher.find() && rawDateText == null) {
                rawDateText = dateMatcher.group(0).trim();
                startDate = normalizeDateToken(dateMatcher.group(1).trim());
                endDate = normalizeDateToken(dateMatcher.group(2).trim());
            }

            // 5. Name extraction (first line before bullet points or descriptions)
            if (name == null && !line.startsWith("•") && !line.startsWith("-") && !line.startsWith("*") && !line.matches("^\\d+\\.\\s+.*")) {
                // If separator exists: "Project Title | Technologies: React, Node"
                if (line.contains(" | ") || line.contains(" - ")) {
                    String[] parts = line.split("(?:\\s+\\|\\s+|\\s+-\\s+)", 2);
                    name = parts[0].trim();
                    // Check if second part has technologies
                    for (String candidate : COMMON_TECH_TERMS) {
                        if (Pattern.compile("\\b" + Pattern.quote(candidate) + "\\b", Pattern.CASE_INSENSITIVE).matcher(parts[1]).find()) {
                            if (!technologies.contains(candidate)) {
                                technologies.add(candidate);
                            }
                        }
                    }
                } else {
                    name = line;
                }
                headerLinesConsumed++;
                continue;
            }

            // 6. Bullet responsibilities or narrative description
            if (line.startsWith("•") || line.startsWith("-") || line.startsWith("*") || line.matches("^\\d+\\.\\s+.*")) {
                String cleanBullet = line.replaceFirst("^[•\\-*▪▫–—\\s]*\\s*|^\\d+\\.\\s*", "").trim();
                if (!cleanBullet.isEmpty()) {
                    responsibilities.add(cleanBullet);
                }
            } else {
                if (!responsibilities.isEmpty()) {
                    // Wrapped line continuation of previous bullet point
                    int lastIdx = responsibilities.size() - 1;
                    responsibilities.set(lastIdx, responsibilities.get(lastIdx) + " " + line);
                } else {
                    if (descBuilder.length() > 0) descBuilder.append(" ");
                    descBuilder.append(line);
                }
            }
        }

        if (name == null || name.isBlank()) {
            return null;
        }

        // Clean out pipe, repo/demo indicators, or trailing artifacts from name
        name = name.replaceAll("(?i)\\s*(?:↗|\\?|\\|)?\\s*(?:GitHub\\s*Repository|Live\\s*Demo|Repo|Demo|Source\\s*Code)\\s*(?:↗|\\?|\\|)?", "").trim();
        if (name.contains("|")) {
            name = name.split("\\|")[0].trim();
        }

        if (technologies.isEmpty()) {
            // Scan block text for common explicit tech terms
            for (String knownTech : COMMON_TECH_TERMS) {
                if (Pattern.compile("\\b" + Pattern.quote(knownTech) + "\\b", Pattern.CASE_INSENSITIVE).matcher(fullBlockText).find()) {
                    if (!technologies.contains(knownTech)) {
                        technologies.add(knownTech);
                    }
                }
            }
        }

        if (rawDateText == null) {
            warnings.add("Project timeline or dates not specified");
        }

        return ExtractedProjectRecord.builder()
                .name(name)
                .description(descBuilder.length() > 0 ? descBuilder.toString() : (responsibilities.isEmpty() ? null : responsibilities.get(0)))
                .responsibilities(responsibilities)
                .technologies(technologies)
                .projectUrl(demoUrl != null ? demoUrl : repoUrl)
                .repositoryUrl(repoUrl)
                .demoUrl(demoUrl)
                .startDate(startDate)
                .endDate(endDate)
                .rawDateText(rawDateText)
                .status(endDate != null && (endDate.equalsIgnoreCase("Present") || endDate.equalsIgnoreCase("Ongoing")) ? "In Progress" : "Completed")
                .roleOrTeam(roleOrTeam)
                .rawText(fullBlockText)
                .sourceSection(sectionName != null ? sectionName : "PROJECTS")
                .startLine(startLineOffset)
                .endLine(startLineOffset + block.size() - 1)
                .warnings(warnings)
                .build();
    }

    private List<ExtractedProjectRecord> scanWholeTextForProjects(String text) {
        List<ExtractedProjectRecord> results = new ArrayList<>();
        String[] lines = text.split("\\r?\\n");
        boolean inSection = false;
        List<String> projLines = new ArrayList<>();
        int startLine = 1;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            String upper = line.toUpperCase(Locale.ROOT);

            if (upper.equals("PROJECTS") || upper.equals("KEY PROJECTS") || upper.equals("ACADEMIC PROJECTS") || upper.equals("PERSONAL PROJECTS")
                    || upper.endsWith(" PROJECTS") || (upper.contains("PROJECTS") && upper.length() < 40)) {
                inSection = true;
                startLine = i + 1;
                continue;
            }

            if (inSection) {
                if (upper.equals("EXPERIENCE") || upper.equals("EDUCATION") || upper.equals("SKILLS") || upper.equals("CERTIFICATIONS") || upper.equals("LANGUAGES")) {
                    break;
                }
                projLines.add(line);
            }
        }

        if (!projLines.isEmpty()) {
            results.addAll(parseProjectSection(String.join("\n", projLines), "PROJECTS (FALLBACK)", startLine));
        }

        return results;
    }

    private String normalizeDateToken(String token) {
        if (token == null) return null;
        String trimmed = token.trim();
        Matcher num = Pattern.compile("^(\\d{1,2})/((?:19|20)?\\d{2})$").matcher(trimmed);
        if (num.matches()) {
            int m = Integer.parseInt(num.group(1));
            String y = num.group(2);
            int year = Integer.parseInt(y);
            int fullYear = year < 50 ? 2000 + year : 1900 + year;
            return String.format(Locale.ROOT, "%04d-%02d", fullYear, m);
        }
        Matcher my = Pattern.compile("^(Jan[a-z]*|Feb[a-z]*|Mar[a-z]*|Apr[a-z]*|May|Jun[a-z]*|Jul[a-z]*|Aug[a-z]*|Sep[a-z]*|Oct[a-z]*|Nov[a-z]*|Dec[a-z]*)\\.?,?\\s+((?:19|20)\\d{2})$", Pattern.CASE_INSENSITIVE).matcher(trimmed);
        if (my.matches()) {
            String mStr = my.group(1).substring(0, 3).toLowerCase(Locale.ROOT);
            String y = my.group(2);
            String mm = switch (mStr) {
                case "jan" -> "01";
                case "feb" -> "02";
                case "mar" -> "03";
                case "apr" -> "04";
                case "may" -> "05";
                case "jun" -> "06";
                case "jul" -> "07";
                case "aug" -> "08";
                case "sep" -> "09";
                case "oct" -> "10";
                case "nov" -> "11";
                case "dec" -> "12";
                default -> "01";
            };
            return y + "-" + mm;
        }
        Matcher yOnly = Pattern.compile("^((?:19|20)\\d{2})$").matcher(trimmed);
        if (yOnly.matches()) {
            return yOnly.group(1);
        }
        return trimmed;
    }
}

