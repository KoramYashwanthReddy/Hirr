package com.hyrrapp.modules.resumeintelligence.qualifications.engine;

import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedCertificationRecord;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic rule-based extractor for professional certifications, licenses,
 * credentials, issuing bodies, expiration dates, and credential identifiers.
 */
@Component
public class CertificationExtractor {

    private static final List<String> COMMON_ISSUERS = List.of(
            "Amazon Web Services", "AWS", "Microsoft", "Azure", "Google Cloud", "GCP",
            "Oracle", "Cisco", "CompTIA", "Project Management Institute", "PMI", "Scrum.org",
            "Scrum Alliance", "Salesforce", "HashiCorp", "Red Hat", "Linux Foundation",
            "Kubernetes", "CNCF", "Docker", "ISACA", "ISC2", "Coursera", "edX", "Udemy",
            "Stanford Online", "MIT Professional", "HarvardX", "DeepLearning.AI"
    );

    private static final Pattern CERT_DATE_PATTERN = Pattern.compile(
            "\\b(?:" +
                    "(?:Issued|Earned|Obtained)\\s*[:=-]?\\s*((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\.?\\s*(?:19|20)\\d{2}|(?:19|20)\\d{2})|" +
                    "((?:19|20)\\d{2})\\s*(?:[-–—~]|\\bto\\b)\\s*((?:19|20)\\d{2}|Present|Current|Expires?\\s*(?:(?:19|20)\\d{2})?)" +
                    ")\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern EXPIRATION_DATE_PATTERN = Pattern.compile(
            "\\b(?:Expires?|Expiration|Valid\\s+(?:through|until)|Renewal)\\s*[:=-]?\\s*((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\.?\\s*(?:19|20)\\d{2}|(?:19|20)\\d{2})\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern CREDENTIAL_ID_PATTERN = Pattern.compile(
            "\\b(?:Credential\\s+ID|License\\s+#?|Certificate\\s+No\\.?|Verification\\s+Code)\\s*[:=-]?\\s*([A-Za-z0-9-_]{4,40})\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern CREDENTIAL_URL_PATTERN = Pattern.compile(
            "\\b(https?://(?:[a-zA-Z0-9_.-]+\\.)*(?:credly\\.com|badgr\\.com|trailhead\\.salesforce\\.com|coursera\\.org|udemy\\.com|skilljar\\.com|certmetrics\\.com)[^\\s,;\"'<>]+)\\b",
            Pattern.CASE_INSENSITIVE
    );

    public List<ExtractedCertificationRecord> extractCertifications(String fullText, List<RecognizedSection> sections) {
        List<ExtractedCertificationRecord> results = new ArrayList<>();

        // 1. Try to extract from recognized CERTIFICATIONS sections
        List<RecognizedSection> certSections = findCertificationSections(sections);
        if (!certSections.isEmpty()) {
            for (RecognizedSection s : certSections) {
                results.addAll(parseCertSection(s.getContent(), s.getOriginalHeading(), s.getStartLine()));
            }
        }

        // 2. Fallback to scanning whole text if no section recognized
        if (results.isEmpty() && fullText != null && !fullText.isBlank()) {
            results.addAll(scanWholeTextForCertifications(fullText));
        }

        return results;
    }

    private List<RecognizedSection> findCertificationSections(List<RecognizedSection> sections) {
        if (sections == null || sections.isEmpty()) return Collections.emptyList();
        List<RecognizedSection> found = new ArrayList<>();
        for (RecognizedSection s : sections) {
            if (s.getSectionType() == SectionType.CERTIFICATIONS) {
                found.add(s);
            }
        }
        return found;
    }

    private List<ExtractedCertificationRecord> parseCertSection(String content, String headingName, int startLine) {
        if (content == null || content.isBlank()) return Collections.emptyList();

        List<ExtractedCertificationRecord> records = new ArrayList<>();
        String[] lines = content.split("\\r?\\n");
        List<List<String>> blocks = segmentBlocks(lines);

        for (List<String> block : blocks) {
            ExtractedCertificationRecord rec = parseBlock(block, headingName, startLine);
            if (rec != null) {
                records.add(rec);
            }
        }

        return records;
    }

    private List<List<String>> segmentBlocks(String[] lines) {
        List<List<String>> blocks = new ArrayList<>();
        List<String> current = new ArrayList<>();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                if (!current.isEmpty()) {
                    blocks.add(new ArrayList<>(current));
                    current.clear();
                }
                continue;
            }

            // Bullet or numbered item starts a new certification
            if ((trimmed.startsWith("•") || trimmed.startsWith("-") || trimmed.startsWith("*") || trimmed.matches("^\\d+\\.\\s+.*"))
                    && !current.isEmpty()) {
                blocks.add(new ArrayList<>(current));
                current.clear();
            }

            current.add(trimmed);
        }

        if (!current.isEmpty()) {
            blocks.add(current);
        }

        return blocks;
    }

    private ExtractedCertificationRecord parseBlock(List<String> block, String sectionName, int startLineOffset) {
        if (block.isEmpty()) return null;

        String fullBlockText = String.join("\n", block);
        String name = null;
        String issuer = null;
        String issueDate = null;
        String expirationDate = null;
        String rawDateText = null;
        String credentialId = null;
        String credentialUrl = null;
        String status = null;
        List<String> warnings = new ArrayList<>();

        for (int i = 0; i < block.size(); i++) {
            String line = block.get(i).trim();
            String cleanLine = line.replaceFirst("^[•\\-*▪▫–—\\s]*\\s*|^\\d+\\.\\s*", "");

            // 1. Name extraction (first non-date, non-empty line)
            if (name == null && !cleanLine.isEmpty() && !cleanLine.startsWith("Credential ID") && !cleanLine.startsWith("Verification") && !cleanLine.startsWith("http")) {
                if (cleanLine.contains(" | ") || cleanLine.contains(" by ")) {
                    String[] parts = cleanLine.split("(?:\\s+\\|\\s+|\\s+by\\s+)", 2);
                    name = parts[0].trim();
                    if (issuer == null && parts.length > 1) {
                        for (String known : COMMON_ISSUERS) {
                            if (parts[1].trim().equalsIgnoreCase(known)) {
                                issuer = known;
                                break;
                            }
                        }
                    }
                } else if (cleanLine.contains(" - ")) {
                    String[] parts = cleanLine.split("\\s+-\\s+", 2);
                    boolean isKnown = false;
                    for (String known : COMMON_ISSUERS) {
                        if (parts[1].trim().equalsIgnoreCase(known)) {
                            isKnown = true;
                            issuer = known;
                            break;
                        }
                    }
                    if (isKnown) {
                        name = parts[0].trim();
                    } else {
                        name = cleanLine;
                    }
                } else {
                    name = cleanLine;
                }
                continue;
            }

            // 2. Issuer extraction from metadata lines (i > 0)
            if (issuer == null && i > 0) {
                if (cleanLine.contains(" | ") || cleanLine.contains(" by ")) {
                    String[] parts = cleanLine.split("(?:\\s+\\|\\s+|\\s+by\\s+)", 2);
                    String candidate = parts[0].trim();
                    if (!candidate.toLowerCase(Locale.ROOT).startsWith("credential") && !candidate.toLowerCase(Locale.ROOT).startsWith("verification") && !candidate.startsWith("http")) {
                        issuer = candidate;
                    }
                }
                if (issuer == null) {
                    for (String known : COMMON_ISSUERS) {
                        if (Pattern.compile("\\b" + Pattern.quote(known) + "\\b", Pattern.CASE_INSENSITIVE).matcher(cleanLine).find()) {
                            issuer = known;
                            break;
                        }
                    }
                }
            }

            // 3. Issue Date
            Matcher dateMatcher = CERT_DATE_PATTERN.matcher(cleanLine);
            if (dateMatcher.find() && rawDateText == null) {
                rawDateText = dateMatcher.group(0).trim();
                if (dateMatcher.group(1) != null) {
                    issueDate = normalizeDateToken(dateMatcher.group(1).trim());
                } else if (dateMatcher.group(2) != null) {
                    issueDate = normalizeDateToken(dateMatcher.group(2).trim());
                    expirationDate = normalizeDateToken(dateMatcher.group(3).trim());
                }
            }

            // 4. Expiration Date
            Matcher expMatcher = EXPIRATION_DATE_PATTERN.matcher(cleanLine);
            if (expMatcher.find()) {
                expirationDate = normalizeDateToken(expMatcher.group(1).trim());
            }

            // 5. Credential ID
            Matcher idMatcher = CREDENTIAL_ID_PATTERN.matcher(cleanLine);
            if (idMatcher.find()) {
                credentialId = idMatcher.group(1).trim();
            }

            // 6. Credential URL
            Matcher urlMatcher = CREDENTIAL_URL_PATTERN.matcher(cleanLine);
            if (urlMatcher.find()) {
                credentialUrl = urlMatcher.group(1).trim();
            }

            // 7. Status
            if (cleanLine.toLowerCase(Locale.ROOT).contains("active") || cleanLine.toLowerCase(Locale.ROOT).contains("current")) {
                status = "Active";
            } else if (cleanLine.toLowerCase(Locale.ROOT).contains("expired")) {
                status = "Expired";
            }
        }

        if (name == null || name.isBlank()) {
            return null;
        }

        if (issuer == null) {
            warnings.add("Issuing organization not explicitly identified");
        }

        if (rawDateText == null) {
            warnings.add("Certification date not specified");
        }

        return ExtractedCertificationRecord.builder()
                .name(name)
                .issuingOrganization(issuer)
                .issueDate(issueDate)
                .expirationDate(expirationDate)
                .rawDateText(rawDateText)
                .credentialId(credentialId)
                .credentialUrl(credentialUrl)
                .status(status != null ? status : (expirationDate != null ? "Active" : null))
                .rawText(fullBlockText)
                .sourceSection(sectionName != null ? sectionName : "CERTIFICATIONS")
                .startLine(startLineOffset)
                .endLine(startLineOffset + block.size() - 1)
                .warnings(warnings)
                .build();
    }

    private List<ExtractedCertificationRecord> scanWholeTextForCertifications(String text) {
        List<ExtractedCertificationRecord> results = new ArrayList<>();
        String[] lines = text.split("\\r?\\n");
        boolean inSection = false;
        List<String> certLines = new ArrayList<>();
        int startLine = 1;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            String upper = line.toUpperCase(Locale.ROOT);

            if (upper.equals("CERTIFICATIONS") || upper.equals("CERTIFICATES") || upper.equals("LICENSES & CERTIFICATIONS") || upper.equals("CERTIFICATIONS & LICENSES") || upper.equals("CREDENTIALS") || upper.startsWith("CERTIFICATION") || upper.startsWith("CERTIFICATE") || upper.contains("CERTIFICATION")) {
                inSection = true;
                startLine = i + 1;
                continue;
            }

            if (inSection) {
                if (upper.equals("EXPERIENCE") || upper.equals("WORK EXPERIENCE") || upper.equals("EDUCATION") || upper.equals("SKILLS") || upper.equals("PROJECTS") || upper.equals("LANGUAGES")) {
                    break;
                }
                certLines.add(line);
            }
        }

        if (!certLines.isEmpty()) {
            results.addAll(parseCertSection(String.join("\n", certLines), "CERTIFICATIONS (FALLBACK)", startLine));
        }

        return results;
    }

    private String normalizeDateToken(String token) {
        if (token == null) return null;
        String trimmed = token.trim();
        Matcher numM = Pattern.compile("^(0?[1-9]|1[0-2])/(?:19|20)?(\\d{2})$").matcher(trimmed);
        if (numM.matches()) {
            int m = Integer.parseInt(numM.group(1));
            String y = numM.group(2);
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

