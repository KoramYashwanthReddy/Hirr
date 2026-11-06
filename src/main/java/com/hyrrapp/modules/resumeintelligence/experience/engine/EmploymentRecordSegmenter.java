package com.hyrrapp.modules.resumeintelligence.experience.engine;

import com.hyrrapp.modules.resumeintelligence.experience.enums.EmploymentType;
import com.hyrrapp.modules.resumeintelligence.experience.enums.LocationType;
import com.hyrrapp.modules.resumeintelligence.experience.enums.RecordCompleteness;
import com.hyrrapp.modules.resumeintelligence.experience.model.ExtractedExperienceRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Deterministically segments continuous employment section text into discrete career records.
 * Supports promotions, multi-role entries at the same company, and varied header orderings.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmploymentRecordSegmenter {

    private final EmploymentDateExtractor dateExtractor;
    private final JobTitleExtractor jobTitleExtractor;
    private final EmployerExtractor employerExtractor;
    private final EmploymentMetadataExtractor metadataExtractor;
    private final EmploymentContentExtractor contentExtractor;

    private static class RawRecordBlock {
        int startLineOffset;
        int endLineOffset;
        List<String> lines = new ArrayList<>();
    }

    public List<ExtractedExperienceRecord> segmentRecords(String sectionText, String sectionName, int baseLineOffset) {
        if (sectionText == null || sectionText.isBlank()) {
            return Collections.emptyList();
        }

        String[] rawLines = sectionText.split("\r?\n");
        List<RawRecordBlock> blocks = divideIntoBlocks(rawLines, baseLineOffset);

        List<ExtractedExperienceRecord> records = new ArrayList<>();
        String activeCompanyContext = null;

        for (int i = 0; i < blocks.size(); i++) {
            RawRecordBlock block = blocks.get(i);
            if (block.lines.isEmpty()) continue;

            ExtractedExperienceRecord record = parseBlock(block, i + 1, sectionName, activeCompanyContext);
            if (record != null) {
                if (record.getCompanyName() != null && !record.getCompanyName().isBlank()) {
                    activeCompanyContext = record.getCompanyName();
                }
                records.add(record);
            }
        }

        return records;
    }

    private List<RawRecordBlock> divideIntoBlocks(String[] rawLines, int baseLineOffset) {
        List<RawRecordBlock> blocks = new ArrayList<>();
        RawRecordBlock currentBlock = null;

        for (int i = 0; i < rawLines.length; i++) {
            String line = rawLines[i];
            int currentLineNum = baseLineOffset + i + 1;
            boolean hasDateRange = dateExtractor.extractDateRange(line).isPresent();

            if (hasDateRange) {
                // If the previous block already has content and dates, this line begins a new record block
                // Unless the previous block has ONLY 1 line which might be a company name or job title header!
                if (currentBlock != null && currentBlock.lines.size() > 1 && containsDateRange(currentBlock)) {
                    // Check if previous line was a title/company line that belongs to THIS new record
                    String prevLine = currentBlock.lines.get(currentBlock.lines.size() - 1);
                    if (isHeaderCandidate(prevLine)) {
                        currentBlock.lines.remove(currentBlock.lines.size() - 1);
                        blocks.add(currentBlock);

                        currentBlock = new RawRecordBlock();
                        currentBlock.startLineOffset = currentLineNum - 1;
                        currentBlock.lines.add(prevLine);
                        currentBlock.lines.add(line);
                    } else {
                        blocks.add(currentBlock);
                        currentBlock = new RawRecordBlock();
                        currentBlock.startLineOffset = currentLineNum;
                        currentBlock.lines.add(line);
                    }
                } else if (currentBlock == null) {
                    currentBlock = new RawRecordBlock();
                    currentBlock.startLineOffset = currentLineNum;
                    currentBlock.lines.add(line);
                } else {
                    currentBlock.lines.add(line);
                }
            } else {
                if (currentBlock == null) {
                    currentBlock = new RawRecordBlock();
                    currentBlock.startLineOffset = currentLineNum;
                }
                currentBlock.lines.add(line);
            }
            if (currentBlock != null) {
                currentBlock.endLineOffset = currentLineNum;
            }
        }

        if (currentBlock != null && !currentBlock.lines.isEmpty()) {
            blocks.add(currentBlock);
        }

        return blocks;
    }

    private boolean containsDateRange(RawRecordBlock block) {
        for (String line : block.lines) {
            if (dateExtractor.extractDateRange(line).isPresent()) {
                return true;
            }
        }
        return false;
    }

    private boolean isHeaderCandidate(String line) {
        if (line == null || line.isBlank()) return false;
        String trimmed = line.trim();
        if (trimmed.startsWith("•") || trimmed.startsWith("-") || trimmed.startsWith("*")) {
            return false;
        }
        return jobTitleExtractor.isLikelyJobTitle(trimmed) || employerExtractor.isValidEmployerCandidate(trimmed);
    }

    private ExtractedExperienceRecord parseBlock(RawRecordBlock block, int orderIndex, String sectionName, String inheritedCompany) {
        List<String> lines = block.lines;
        if (lines.isEmpty()) return null;

        String company = null;
        String jobTitle = null;
        String rawDateRange = null;
        String startDate = null;
        String endDate = null;
        boolean isCurrent = false;
        boolean isDateAmbiguous = false;
        String location = null;
        LocationType locationType = LocationType.UNSPECIFIED;
        EmploymentType employmentType = EmploymentType.UNSPECIFIED;
        List<String> warnings = new ArrayList<>();

        int headerLinesConsumed = 0;
        int maxHeaderScan = Math.min(lines.size(), 6);

        for (int i = 0; i < maxHeaderScan; i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty()) {
                headerLinesConsumed++;
                continue;
            }

            // Stop header scan once we hit a bullet point
            if (line.startsWith("•") || line.startsWith("-") || line.startsWith("*")) {
                break;
            }

            // 1. Date extraction
            Optional<EmploymentDateExtractor.DateRangeResult> dateOpt = dateExtractor.extractDateRange(line);
            if (dateOpt.isPresent() && rawDateRange == null) {
                EmploymentDateExtractor.DateRangeResult d = dateOpt.get();
                rawDateRange = d.getRawDateRange();
                startDate = d.getStartDate();
                endDate = d.getEndDate();
                isCurrent = d.isCurrent();
                isDateAmbiguous = d.isAmbiguous();
                warnings.addAll(d.getWarnings());
            }

            // 2. Metadata (Location, Employment Type)
            EmploymentMetadataExtractor.MetadataExtractionResult meta = metadataExtractor.extractMetadata(line);
            if (locationType == LocationType.UNSPECIFIED && meta.getLocationType() != LocationType.UNSPECIFIED) {
                locationType = meta.getLocationType();
            }
            if (employmentType == EmploymentType.UNSPECIFIED && meta.getEmploymentType() != EmploymentType.UNSPECIFIED) {
                employmentType = meta.getEmploymentType();
            }
            if (location == null && meta.getLocation() != null) {
                location = meta.getLocation();
            }

            // 3. Job title extraction
            Optional<JobTitleExtractor.JobTitleExtractionResult> titleOpt = jobTitleExtractor.extractJobTitleFromLine(line);
            if (titleOpt.isPresent()) {
                JobTitleExtractor.JobTitleExtractionResult res = titleOpt.get();
                if (jobTitle == null) {
                    jobTitle = res.getJobTitle();
                }
                if (company == null && res.getCompanionEmployer() != null) {
                    String companion = res.getCompanionEmployer().trim();
                    if (companion.contains("|")) {
                        companion = companion.split("\\|")[0].trim();
                    } else if (companion.contains("•")) {
                        companion = companion.split("•")[0].trim();
                    }
                    if (employerExtractor.isValidEmployerCandidate(companion)) {
                        company = companion;
                    }
                }
            }

            // 4. Employer extraction if still missing
            if (company == null) {
                Optional<String> empOpt = employerExtractor.extractEmployerFromLine(line);
                if (empOpt.isPresent()) {
                    String extracted = empOpt.get().trim();
                    if (extracted.contains("|")) {
                        extracted = extracted.split("\\|")[0].trim();
                    }
                    company = extracted;
                }
            }

            headerLinesConsumed++;
        }

        // Handle promotions / multi-role entries at same company where company was inherited
        if (company == null && inheritedCompany != null && jobTitle != null) {
            company = inheritedCompany;
            warnings.add("Company inherited from parent organization context: " + inheritedCompany);
        }

        // Content extraction from remaining lines
        List<String> bodyLines = new ArrayList<>();
        for (int i = headerLinesConsumed; i < lines.size(); i++) {
            bodyLines.add(lines.get(i));
        }

        EmploymentContentExtractor.ContentExtractionResult content = contentExtractor.extractContent(bodyLines);

        // Calculate completeness
        RecordCompleteness completeness;
        if (company != null && jobTitle != null && rawDateRange != null) {
            completeness = RecordCompleteness.COMPLETE;
        } else if (rawDateRange == null && company != null && jobTitle != null) {
            completeness = RecordCompleteness.MISSING_DATES;
            warnings.add("Employment date range is missing");
        } else if (jobTitle == null && company != null) {
            completeness = RecordCompleteness.MISSING_TITLE;
            warnings.add("Job title could not be identified");
        } else if (company == null && jobTitle != null) {
            completeness = RecordCompleteness.MISSING_COMPANY;
            warnings.add("Employer organization could not be identified");
        } else {
            completeness = RecordCompleteness.INCOMPLETE;
            warnings.add("Multiple essential fields missing for employment record");
        }

        return ExtractedExperienceRecord.builder()
                .recordId("EXP-" + orderIndex)
                .orderIndex(orderIndex)
                .companyName(company)
                .jobTitle(jobTitle)
                .rawDateRange(rawDateRange)
                .startDate(startDate)
                .endDate(endDate)
                .isCurrent(isCurrent)
                .isDateAmbiguous(isDateAmbiguous)
                .location(location)
                .locationType(locationType)
                .employmentType(employmentType)
                .description(content.getDescription())
                .responsibilities(content.getResponsibilities())
                .achievements(content.getAchievements())
                .sourceSection(sectionName)
                .startLine(block.startLineOffset)
                .endLine(block.endLineOffset)
                .completeness(completeness)
                .warnings(warnings)
                .build();
    }
}

