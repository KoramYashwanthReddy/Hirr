package com.hyrrapp.modules.resumeintelligence.qualifications.engine;

import com.hyrrapp.modules.resumeintelligence.qualifications.enums.DegreeType;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedEducationRecord;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic rule-based extractor for academic qualifications, degrees, institutions,
 * dates, fields of study, academic grades, and honors.
 */
@Component
public class EducationExtractor {

    private static final Pattern DEGREE_PATTERN = Pattern.compile(
            "\\b(?:" +
                    "Bachelor(?:'s)?\\s+(?:of\\s+[A-Za-z\\s]+|Degree)?|" +
                    "Master(?:'s)?\\s+(?:of\\s+[A-Za-z\\s]+|Degree)?|" +
                    "Doctor(?:ate)?\\s+(?:of\\s+[A-Za-z\\s]+|Degree)?|" +
                    "Ph\\.?D\\.?|" +
                    "B\\.?S(?:c)?\\.?|B\\.?Tech\\.?|B\\.?E\\.?|B\\.?A\\.?|B\\.?B\\.?A\\.?|B\\.?C\\.?A\\.?|" +
                    "M\\.?S(?:c)?\\.?|M\\.?Tech\\.?|M\\.?E\\.?|M\\.?A\\.?|M\\.?B\\.?A\\.?|M\\.?C\\.?A\\.?|" +
                    "Associate(?:'s)?\\s+Degree|" +
                    "Diploma(?:\\s+in\\s+[A-Za-z\\s]+)?|" +
                    "High\\s+School\\s+Diploma|Secondary\\s+School|Senior\\s+Secondary|Intermediate" +
                    ")\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern INSTITUTION_PATTERN = Pattern.compile(
            "\\b(?:(?:[A-Z][A-Za-z&.,'\\s-]*?\\s+)?(?:University|College|Institute|School|Academy|Polytechnic)(?:\\s+of\\s+[A-Z][A-Za-z\\s]+)?(?:,\\s*[A-Za-z\\s]+)?)\\b"
    );

    private static final Pattern FIELD_OF_STUDY_PATTERN = Pattern.compile(
            "(?:in|major(?:ing)?\\s+in|specialization\\s+in)\\s+([A-Za-z\\s&/]+?)(?:[,|;•\n]|$|\\bwith\\b|\\bGPA\\b|\\bCGPA\\b|\\b\\d{4}\\b)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern GRADE_PATTERN = Pattern.compile(
            "\\b(?:" +
                    "(?:CGPA|GPA)\\s*[:=-]?\\s*([0-9.]+(?:\\s*/\\s*[0-9.]+)?)|" +
                    "([0-9]{1,2}(?:\\.[0-9]{1,2})?%\\s*(?:Marks|Score|Percentage)?)|" +
                    "(First\\s+Class(?:\\s+with\\s+Distinction)?|Second\\s+Class|Distinction|Honors|Dean's\\s+List|Cum\\s+Laude|Magna\\s+Cum\\s+Laude|Summa\\s+Cum\\s+Laude)" +
                    ")\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern MONTH_YEAR_RANGE_PATTERN = Pattern.compile(
            "\\b((?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:tember)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)[a-z]*\\.?,?\\s+(?:19|20)\\d{2}|(?:0?[1-9]|1[0-2])/(?:19|20)\\d{2})\\s*(?:[-–—~]|\\bto\\b)\\s*((?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:tember)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)[a-z]*\\.?,?\\s+(?:19|20)\\d{2}|(?:0?[1-9]|1[0-2])/(?:19|20)\\d{2}|Present|Current|Ongoing|Expected(?:\\s+(?:(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\.?,?\\s+)?(?:19|20)\\d{2})?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern EDU_YEAR_RANGE_PATTERN = Pattern.compile(
            "\\b((?:19|20)\\d{2})\\s*(?:[-–—~]|\\bto\\b)\\s*((?:19|20)\\d{2}|Present|Current|Ongoing|Expected\\s*(?:(?:19|20)\\d{2})?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern GRADUATION_YEAR_PATTERN = Pattern.compile(
            "(?:Graduated|Graduation|Expected|Class\\s+of)?\\s*(?:(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*,?\\s*)?\\b((?:19|20)\\d{2})\\b",
            Pattern.CASE_INSENSITIVE
    );

    public List<ExtractedEducationRecord> extractEducationRecords(String fullText, List<RecognizedSection> sections) {
        List<ExtractedEducationRecord> results = new ArrayList<>();

        // 1. Try to extract from recognized EDUCATION sections
        List<RecognizedSection> eduSections = findEducationSections(sections);
        if (!eduSections.isEmpty()) {
            for (RecognizedSection s : eduSections) {
                results.addAll(parseEducationSection(s.getContent(), s.getOriginalHeading(), s.getStartLine()));
            }
        }

        // 2. Fallback to scanning whole text if no education section recognized
        if (results.isEmpty() && fullText != null && !fullText.isBlank()) {
            results.addAll(scanWholeTextForEducation(fullText));
        }

        return results;
    }

    private List<RecognizedSection> findEducationSections(List<RecognizedSection> sections) {
        if (sections == null || sections.isEmpty()) return Collections.emptyList();
        List<RecognizedSection> found = new ArrayList<>();
        for (RecognizedSection s : sections) {
            if (s.getSectionType() == SectionType.EDUCATION) {
                found.add(s);
            }
        }
        return found;
    }

    private List<ExtractedEducationRecord> parseEducationSection(String content, String headingName, int startLine) {
        if (content == null || content.isBlank()) return Collections.emptyList();

        List<ExtractedEducationRecord> records = new ArrayList<>();
        String[] lines = content.split("\\r?\\n");
        List<List<String>> recordBlocks = segmentBlocks(lines);

        for (List<String> block : recordBlocks) {
            ExtractedEducationRecord rec = parseBlock(block, headingName, startLine);
            if (rec != null) {
                records.add(rec);
            }
        }

        return records;
    }

    private List<List<String>> segmentBlocks(String[] lines) {
        List<List<String>> blocks = new ArrayList<>();
        List<String> currentBlock = new ArrayList<>();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                if (!currentBlock.isEmpty()) {
                    blocks.add(new ArrayList<>(currentBlock));
                    currentBlock.clear();
                }
                continue;
            }

            // If line contains a degree or an institution and currentBlock already has a degree, start new block
            if (!currentBlock.isEmpty() && containsDegree(trimmed) && blockContainsDegree(currentBlock)) {
                blocks.add(new ArrayList<>(currentBlock));
                currentBlock.clear();
            }

            currentBlock.add(trimmed);
        }

        if (!currentBlock.isEmpty()) {
            blocks.add(currentBlock);
        }

        return blocks;
    }

    private boolean containsDegree(String line) {
        return DEGREE_PATTERN.matcher(line).find();
    }

    private boolean blockContainsDegree(List<String> block) {
        for (String l : block) {
            if (containsDegree(l)) return true;
        }
        return false;
    }

    private ExtractedEducationRecord parseBlock(List<String> block, String sectionName, int startLineOffset) {
        if (block.isEmpty()) return null;

        String fullBlockText = String.join("\n", block);
        String qualification = null;
        DegreeType degreeType = DegreeType.OTHER;
        String fieldOfStudy = null;
        String institution = null;
        String location = null;
        String startDate = null;
        String endDate = null;
        String graduationDate = null;
        boolean isCurrent = false;
        String rawDateText = null;
        String grade = null;
        String distinctions = null;
        StringBuilder descBuilder = new StringBuilder();
        List<String> warnings = new ArrayList<>();

        for (String line : block) {
            // Check for Degree
            Matcher degMatcher = DEGREE_PATTERN.matcher(line);
            if (degMatcher.find()) {
                if (qualification == null) {
                    qualification = degMatcher.group(0).trim();
                    degreeType = classifyDegree(qualification);
                }
            }

            // Check for Institution
            if (institution == null && (line.contains("University") || line.contains("College") || line.contains("Institute") || line.contains("School"))) {
                if (line.contains("|")) {
                    String[] parts = line.split("\\|");
                    for (String p : parts) {
                        String cleanP = p.trim();
                        if (cleanP.contains("University") || cleanP.contains("College") || cleanP.contains("Institute") || cleanP.contains("School")) {
                            institution = cleanP;
                            break;
                        }
                    }
                }
            }
            if (institution == null) {
                Matcher instMatcher = INSTITUTION_PATTERN.matcher(line);
                if (instMatcher.find()) {
                    institution = instMatcher.group(0).trim();
                } else if (line.contains("University") || line.contains("College") || line.contains("Institute") || line.contains("School")) {
                    String[] parts = line.split("[-|•]");
                    for (String p : parts) {
                        String cleanP = p.trim();
                        if (cleanP.contains("University") || cleanP.contains("College") || cleanP.contains("Institute") || cleanP.contains("School")) {
                            institution = cleanP;
                            break;
                        }
                    }
                }
            }

            // Check for Field of Study
            Matcher fieldMatcher = FIELD_OF_STUDY_PATTERN.matcher(line);
            if (fieldMatcher.find()) {
                if (fieldOfStudy == null) {
                    fieldOfStudy = fieldMatcher.group(1).trim();
                }
            }

            // Check for Grade (GPA / CGPA prioritized)
            Matcher gpaMatcher = Pattern.compile("\\b(?:CGPA|GPA)\\s*[:=-]?\\s*([0-9.]+(?:\\s*/\\s*[0-9.]+)?)\\b", Pattern.CASE_INSENSITIVE).matcher(line);
            if (gpaMatcher.find()) {
                grade = gpaMatcher.group(0).trim();
            } else if (grade == null) {
                Matcher gradeMatcher = GRADE_PATTERN.matcher(line);
                if (gradeMatcher.find()) {
                    grade = gradeMatcher.group(0).trim();
                }
            }

            // Check for Distinctions
            String lineLower = line.toLowerCase(Locale.ROOT);
            if (lineLower.contains("distinction") || lineLower.contains("cum laude") || lineLower.contains("dean") || lineLower.contains("honor") || lineLower.contains("gold medalist") || lineLower.contains("fellowship")) {
                if (line.contains("|")) {
                    for (String part : line.split("\\|")) {
                        String pLower = part.toLowerCase(Locale.ROOT);
                        if (pLower.contains("distinction") || pLower.contains("cum laude") || pLower.contains("dean") || pLower.contains("honor") || pLower.contains("gold medalist") || pLower.contains("fellowship")) {
                            distinctions = part.trim();
                            break;
                        }
                    }
                } else {
                    distinctions = line.trim();
                }
            }

            // Check for Date Range (Month-Year takes priority over Year-only)
            Matcher mRangeMatcher = MONTH_YEAR_RANGE_PATTERN.matcher(line);
            Matcher yRangeMatcher = EDU_YEAR_RANGE_PATTERN.matcher(line);

            if (mRangeMatcher.find()) {
                if (rawDateText == null) {
                    rawDateText = mRangeMatcher.group(0).trim();
                    startDate = normalizeDateToken(mRangeMatcher.group(1).trim());
                    String endPart = mRangeMatcher.group(2).trim();
                    if (endPart.equalsIgnoreCase("Present") || endPart.equalsIgnoreCase("Current") || endPart.equalsIgnoreCase("Ongoing")) {
                        isCurrent = true;
                    } else {
                        endDate = normalizeDateToken(endPart);
                        graduationDate = endDate;
                    }
                }
            } else if (yRangeMatcher.find()) {
                if (rawDateText == null) {
                    rawDateText = yRangeMatcher.group(0).trim();
                    startDate = normalizeDateToken(yRangeMatcher.group(1).trim());
                    String endPart = yRangeMatcher.group(2).trim();
                    if (endPart.equalsIgnoreCase("Present") || endPart.equalsIgnoreCase("Current") || endPart.equalsIgnoreCase("Ongoing")) {
                        isCurrent = true;
                    } else {
                        endDate = normalizeDateToken(endPart);
                        graduationDate = endDate;
                    }
                }
            } else if (rawDateText == null) {
                Matcher gradMatcher = GRADUATION_YEAR_PATTERN.matcher(line);
                if (gradMatcher.find()) {
                    rawDateText = gradMatcher.group(0).trim();
                    graduationDate = normalizeDateToken(gradMatcher.group(1).trim());
                    endDate = graduationDate;
                }
            }

            // Location
            if (line.matches(".*\\b[A-Z][a-zA-Z\\s]+,\\s*[A-Z]{2}\\b.*") && location == null) {
                Matcher locMatcher = Pattern.compile("\\b([A-Z][a-zA-Z\\s]+,\\s*[A-Z]{2})\\b").matcher(line);
                if (locMatcher.find()) {
                    location = locMatcher.group(1).trim();
                }
            }

            // Description / notes
            if (!line.startsWith("•") && !line.startsWith("-") && descBuilder.length() < 250) {
                if (qualification != null && !line.contains(qualification) && (institution == null || !line.contains(institution))) {
                    if (descBuilder.length() > 0) descBuilder.append(" ");
                    descBuilder.append(line);
                }
            }
        }

        // Validate minimum required attributes for an education record
        if (qualification == null && institution == null) {
            return null; // Not enough deterministic evidence
        }

        if (qualification == null) {
            qualification = "Degree / Coursework";
            warnings.add("Exact degree title not specified in source entry");
        }

        if (institution == null) {
            warnings.add("Educational institution or university name not detected");
        }

        if (rawDateText == null) {
            warnings.add("Graduation date or study period not specified");
        }

        return ExtractedEducationRecord.builder()
                .qualification(qualification)
                .degreeType(degreeType)
                .fieldOfStudy(fieldOfStudy)
                .institution(institution)
                .location(location)
                .startDate(startDate)
                .endDate(endDate)
                .graduationDate(graduationDate)
                .isCurrent(isCurrent)
                .rawDateText(rawDateText)
                .grade(grade)
                .distinctions(distinctions)
                .description(descBuilder.length() > 0 ? descBuilder.toString() : null)
                .rawText(fullBlockText)
                .sourceSection(sectionName != null ? sectionName : "EDUCATION")
                .startLine(startLineOffset)
                .endLine(startLineOffset + block.size() - 1)
                .warnings(warnings)
                .build();
    }

    private DegreeType classifyDegree(String text) {
        if (text == null) return DegreeType.OTHER;
        String clean = text.toLowerCase(Locale.ROOT);
        if (clean.contains("ph.d") || clean.contains("phd") || clean.contains("doctor")) return DegreeType.DOCTORATE;
        if (clean.contains("master") || clean.contains("m.s") || clean.contains("m.tech") || clean.contains("mba") || clean.contains("m.a") || clean.contains("m.e") || clean.contains("mca")) return DegreeType.MASTERS;
        if (clean.contains("bachelor") || clean.contains("b.s") || clean.contains("b.tech") || clean.contains("b.e") || clean.contains("b.a") || clean.contains("bba") || clean.contains("bca")) return DegreeType.BACHELORS;
        if (clean.contains("associate")) return DegreeType.ASSOCIATE;
        if (clean.contains("diploma")) return DegreeType.DIPLOMA;
        if (clean.contains("high school") || clean.contains("secondary") || clean.contains("intermediate")) return DegreeType.HIGH_SCHOOL;
        if (clean.contains("certificate")) return DegreeType.CERTIFICATE;
        return DegreeType.OTHER;
    }

    private List<ExtractedEducationRecord> scanWholeTextForEducation(String text) {
        List<ExtractedEducationRecord> results = new ArrayList<>();
        String[] lines = text.split("\\r?\\n");
        boolean inEduSection = false;
        List<String> eduLines = new ArrayList<>();
        int startLine = 1;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            String upper = line.toUpperCase(Locale.ROOT);

            if (upper.equals("EDUCATION") || upper.equals("ACADEMIC BACKGROUND") || upper.equals("QUALIFICATIONS") || upper.equals("ACADEMIC QUALIFICATIONS")) {
                inEduSection = true;
                startLine = i + 1;
                continue;
            }

            if (inEduSection) {
                // Exit when hitting another major section header
                if (upper.equals("EXPERIENCE") || upper.equals("WORK EXPERIENCE") || upper.equals("SKILLS") || upper.equals("PROJECTS") || upper.equals("CERTIFICATIONS")) {
                    break;
                }
                eduLines.add(line);
            }
        }

        if (!eduLines.isEmpty()) {
            results.addAll(parseEducationSection(String.join("\n", eduLines), "EDUCATION (FALLBACK)", startLine));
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

