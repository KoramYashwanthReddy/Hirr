package com.hyrrapp.modules.resumeintelligence.timeline.engine;

import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.timeline.enums.DatePrecision;
import com.hyrrapp.modules.resumeintelligence.timeline.enums.TimelineCalculationStatus;
import com.hyrrapp.modules.resumeintelligence.timeline.enums.TimelineOverallStatus;
import com.hyrrapp.modules.resumeintelligence.timeline.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmploymentTimelineEngineImpl implements EmploymentTimelineEngine {

    private final EmploymentDateParser dateParser;

    @Override
    public ResumeEmploymentTimelineProfile calculateTimeline(
            Long resumeVersionId,
            Long documentId,
            Long candidateId,
            List<ExtractedExperienceRecordDto> experienceRecords,
            LocalDate referenceDate) {

        long startTime = System.currentTimeMillis();
        LocalDate refDate = referenceDate != null ? referenceDate : LocalDate.now();

        if (experienceRecords == null || experienceRecords.isEmpty()) {
            return ResumeEmploymentTimelineProfile.builder()
                    .resumeVersionId(resumeVersionId)
                    .documentId(documentId)
                    .candidateId(candidateId)
                    .status(TimelineOverallStatus.NO_RECORDS)
                    .grossDurationMonths(0)
                    .grossDurationDisplay("0 mos")
                    .distinctDurationMonths(0)
                    .distinctDurationDisplay("0 mos")
                    .rolesCount(0)
                    .overlapsCount(0)
                    .gapsCount(0)
                    .excludedRolesCount(0)
                    .roles(Collections.emptyList())
                    .overlaps(Collections.emptyList())
                    .gaps(Collections.emptyList())
                    .excludedRoles(Collections.emptyList())
                    .warnings(List.of("No employment history records found to calculate timeline"))
                    .referenceDate(refDate)
                    .calculatedAt(LocalDateTime.now())
                    .durationMs(System.currentTimeMillis() - startTime)
                    .build();
        }

        List<TimelineRoleRecord> validRoles = new ArrayList<>();
        List<TimelineRoleRecord> excludedRoles = new ArrayList<>();
        List<String> overallWarnings = new ArrayList<>();

        // 1. Process and parse individual roles
        for (ExtractedExperienceRecordDto rec : experienceRecords) {
            TimelineRoleRecord role = processRoleRecord(rec, refDate, overallWarnings);
            if (role.getStatus() == TimelineCalculationStatus.CALCULATED
                    || role.getStatus() == TimelineCalculationStatus.INSUFFICIENT_PRECISION
                    || role.getStatus() == TimelineCalculationStatus.AMBIGUOUS_DATE
                    || role.getStatus() == TimelineCalculationStatus.PARTIALLY_CALCULATED) {
                validRoles.add(role);
            } else {
                excludedRoles.add(role);
            }
        }

        // Sort valid roles chronologically by startDate
        validRoles.sort(Comparator.comparing(r -> r.getStartDate().getDate()));

        // 2. Overlap Detection
        List<TimelineOverlapRecord> overlaps = detectOverlaps(validRoles);

        // 3. Merged Coverage Intervals & Overlap-Aware Timeline Gap Detection
        List<MergedCoverageBlock> mergedBlocks = mergeCoverageBlocks(validRoles);
        List<TimelineGapRecord> gaps = detectGaps(mergedBlocks);

        // 4. Calculate Aggregate Metrics
        int grossMonths = validRoles.stream().mapToInt(TimelineRoleRecord::getDurationMonths).sum();
        int distinctMonths = mergedBlocks.stream()
                .mapToInt(b -> (int) ChronoUnit.MONTHS.between(YearMonth.from(b.startDate), YearMonth.from(b.endDate)))
                .sum();

        TimelineOverallStatus overallStatus;
        if (!excludedRoles.isEmpty() || !overallWarnings.isEmpty() || hasPartialRoleStatus(validRoles)) {
            overallStatus = TimelineOverallStatus.PARTIAL;
        } else {
            overallStatus = TimelineOverallStatus.COMPLETE;
        }

        return ResumeEmploymentTimelineProfile.builder()
                .resumeVersionId(resumeVersionId)
                .documentId(documentId)
                .candidateId(candidateId)
                .status(overallStatus)
                .grossDurationMonths(grossMonths)
                .grossDurationDisplay(formatDuration(grossMonths))
                .distinctDurationMonths(distinctMonths)
                .distinctDurationDisplay(formatDuration(distinctMonths))
                .rolesCount(experienceRecords.size())
                .overlapsCount(overlaps.size())
                .gapsCount(gaps.size())
                .excludedRolesCount(excludedRoles.size())
                .roles(validRoles)
                .overlaps(overlaps)
                .gaps(gaps)
                .excludedRoles(excludedRoles)
                .warnings(overallWarnings)
                .referenceDate(refDate)
                .calculatedAt(LocalDateTime.now())
                .durationMs(System.currentTimeMillis() - startTime)
                .build();
    }

    private TimelineRoleRecord processRoleRecord(
            ExtractedExperienceRecordDto rec,
            LocalDate refDate,
            List<String> overallWarnings) {

        List<String> roleWarnings = new ArrayList<>();
        if (rec.getWarnings() != null) {
            roleWarnings.addAll(rec.getWarnings());
        }

        ParsedTimelineDate parsedStart = dateParser.parseDate(
                rec.getStartDate(),
                false,
                false,
                refDate
        );

        ParsedTimelineDate parsedEnd = dateParser.parseDate(
                rec.getEndDate(),
                true,
                rec.isCurrent(),
                refDate
        );

        // Check for missing dates
        if (parsedStart.getPrecision() == DatePrecision.MISSING || parsedEnd.getPrecision() == DatePrecision.MISSING) {
            String msg = "Role at " + rec.getCompanyName() + " (" + rec.getJobTitle() + ") has missing date: "
                    + (rec.getRawDateRange() != null ? rec.getRawDateRange() : "No date stated");
            roleWarnings.add(msg);
            overallWarnings.add(msg);
            return TimelineRoleRecord.builder()
                    .recordId(rec.getRecordId())
                    .orderIndex(rec.getOrderIndex())
                    .companyName(rec.getCompanyName())
                    .jobTitle(rec.getJobTitle())
                    .rawDateRange(rec.getRawDateRange())
                    .startDate(parsedStart)
                    .endDate(parsedEnd)
                    .durationMonths(0)
                    .durationDisplay("0 mos")
                    .isCurrent(rec.isCurrent())
                    .status(TimelineCalculationStatus.MISSING_DATE)
                    .warnings(roleWarnings)
                    .build();
        }

        // Check for invalid dates
        if (parsedStart.getPrecision() == DatePrecision.INVALID || parsedEnd.getPrecision() == DatePrecision.INVALID) {
            String msg = "Role at " + rec.getCompanyName() + " (" + rec.getJobTitle() + ") has unparseable date range: " + rec.getRawDateRange();
            roleWarnings.add(msg);
            overallWarnings.add(msg);
            return TimelineRoleRecord.builder()
                    .recordId(rec.getRecordId())
                    .orderIndex(rec.getOrderIndex())
                    .companyName(rec.getCompanyName())
                    .jobTitle(rec.getJobTitle())
                    .rawDateRange(rec.getRawDateRange())
                    .startDate(parsedStart)
                    .endDate(parsedEnd)
                    .durationMonths(0)
                    .durationDisplay("0 mos")
                    .isCurrent(rec.isCurrent())
                    .status(TimelineCalculationStatus.INVALID_DATE)
                    .warnings(roleWarnings)
                    .build();
        }

        LocalDate startDateVal = parsedStart.getDate();
        LocalDate endDateVal = parsedEnd.getDate();

        // Check for inverted date range
        if (startDateVal.isAfter(endDateVal)) {
            String msg = "Role at " + rec.getCompanyName() + " (" + rec.getJobTitle() + ") has inverted dates: start "
                    + startDateVal + " is after end " + endDateVal;
            roleWarnings.add(msg);
            overallWarnings.add(msg);
            return TimelineRoleRecord.builder()
                    .recordId(rec.getRecordId())
                    .orderIndex(rec.getOrderIndex())
                    .companyName(rec.getCompanyName())
                    .jobTitle(rec.getJobTitle())
                    .rawDateRange(rec.getRawDateRange())
                    .startDate(parsedStart)
                    .endDate(parsedEnd)
                    .durationMonths(0)
                    .durationDisplay("0 mos")
                    .isCurrent(rec.isCurrent())
                    .status(TimelineCalculationStatus.INVALID_RANGE)
                    .warnings(roleWarnings)
                    .build();
        }

        // Calculate half-open interval duration in elapsed months
        YearMonth ymStart = YearMonth.from(startDateVal);
        YearMonth ymEnd = YearMonth.from(endDateVal);
        int durationMonths = (int) ChronoUnit.MONTHS.between(ymStart, ymEnd);

        // Special handling for Year-Only precision: e.g. "2020 - 2020" covers 12 calendar months
        if (parsedStart.getPrecision() == DatePrecision.YEAR_ONLY && parsedEnd.getPrecision() == DatePrecision.YEAR_ONLY) {
            if (ymStart.equals(ymEnd)) {
                durationMonths = 12;
            } else {
                durationMonths = (ymEnd.getYear() - ymStart.getYear() + 1) * 12;
            }
            roleWarnings.add("Duration estimated from year-only boundaries (" + parsedStart.getRawText() + " - " + parsedEnd.getRawText() + ")");
        } else if (durationMonths == 0 && !startDateVal.equals(endDateVal)) {
            // Less than a month
            durationMonths = 0;
        }

        TimelineCalculationStatus calcStatus = TimelineCalculationStatus.CALCULATED;
        if (parsedStart.getPrecision() == DatePrecision.AMBIGUOUS || parsedEnd.getPrecision() == DatePrecision.AMBIGUOUS) {
            calcStatus = TimelineCalculationStatus.AMBIGUOUS_DATE;
            roleWarnings.add("Date ordering ambiguity in raw text: " + rec.getRawDateRange());
        } else if (parsedStart.getPrecision() == DatePrecision.YEAR_ONLY || parsedEnd.getPrecision() == DatePrecision.YEAR_ONLY) {
            calcStatus = TimelineCalculationStatus.INSUFFICIENT_PRECISION;
        }

        return TimelineRoleRecord.builder()
                .recordId(rec.getRecordId())
                .orderIndex(rec.getOrderIndex())
                .companyName(rec.getCompanyName())
                .jobTitle(rec.getJobTitle())
                .rawDateRange(rec.getRawDateRange())
                .startDate(parsedStart)
                .endDate(parsedEnd)
                .durationMonths(durationMonths)
                .durationDisplay(formatDuration(durationMonths))
                .isCurrent(rec.isCurrent() || parsedEnd.isCurrent())
                .status(calcStatus)
                .warnings(roleWarnings)
                .build();
    }

    private List<TimelineOverlapRecord> detectOverlaps(List<TimelineRoleRecord> roles) {
        List<TimelineOverlapRecord> overlaps = new ArrayList<>();
        int n = roles.size();
        for (int i = 0; i < n; i++) {
            TimelineRoleRecord a = roles.get(i);
            LocalDate sa = a.getStartDate().getDate();
            LocalDate ea = a.getEndDate().getDate();

            for (int j = i + 1; j < n; j++) {
                TimelineRoleRecord b = roles.get(j);
                LocalDate sb = b.getStartDate().getDate();
                LocalDate eb = b.getEndDate().getDate();

                LocalDate overlapStart = sa.isAfter(sb) ? sa : sb;
                LocalDate overlapEnd = ea.isBefore(eb) ? ea : eb;

                if (overlapStart.isBefore(overlapEnd)) {
                    int overlapMonths = (int) ChronoUnit.MONTHS.between(YearMonth.from(overlapStart), YearMonth.from(overlapEnd));
                    if (overlapMonths > 0) {
                        String explanation = "Concurrent employment (" + formatDuration(overlapMonths) + ") between "
                                + a.getJobTitle() + " at " + a.getCompanyName() + " and "
                                + b.getJobTitle() + " at " + b.getCompanyName();

                        overlaps.add(TimelineOverlapRecord.builder()
                                .roleAId(a.getRecordId())
                                .roleBId(b.getRecordId())
                                .companyA(a.getCompanyName())
                                .companyB(b.getCompanyName())
                                .titleA(a.getJobTitle())
                                .titleB(b.getJobTitle())
                                .overlapStart(overlapStart)
                                .overlapEnd(overlapEnd)
                                .overlapMonths(overlapMonths)
                                .durationDisplay(formatDuration(overlapMonths))
                                .explanation(explanation)
                                .build());
                    }
                }
            }
        }
        return overlaps;
    }

    private List<MergedCoverageBlock> mergeCoverageBlocks(List<TimelineRoleRecord> roles) {
        if (roles.isEmpty()) {
            return Collections.emptyList();
        }

        List<MergedCoverageBlock> blocks = new ArrayList<>();
        MergedCoverageBlock current = null;

        for (TimelineRoleRecord role : roles) {
            LocalDate rStart = role.getStartDate().getDate();
            LocalDate rEnd = role.getEndDate().getDate();

            if (current == null) {
                current = new MergedCoverageBlock(rStart, rEnd, new ArrayList<>(List.of(role)));
            } else {
                if (!rStart.isAfter(current.endDate)) {
                    // Contiguous or overlapping: extend current block
                    if (rEnd.isAfter(current.endDate)) {
                        current.endDate = rEnd;
                    }
                    current.roles.add(role);
                } else {
                    // Disjoint: close current block and open new one
                    blocks.add(current);
                    current = new MergedCoverageBlock(rStart, rEnd, new ArrayList<>(List.of(role)));
                }
            }
        }

        if (current != null) {
            blocks.add(current);
        }

        return blocks;
    }

    private List<TimelineGapRecord> detectGaps(List<MergedCoverageBlock> blocks) {
        List<TimelineGapRecord> gaps = new ArrayList<>();
        if (blocks.size() < 2) {
            return gaps;
        }

        for (int i = 0; i < blocks.size() - 1; i++) {
            MergedCoverageBlock prevBlock = blocks.get(i);
            MergedCoverageBlock nextBlock = blocks.get(i + 1);

            LocalDate gapStart = prevBlock.endDate;
            LocalDate gapEnd = nextBlock.startDate;

            if (gapStart.isBefore(gapEnd)) {
                int gapMonths = (int) ChronoUnit.MONTHS.between(YearMonth.from(gapStart), YearMonth.from(gapEnd));
                if (gapMonths > 0) {
                    TimelineRoleRecord prevRole = prevBlock.roles.get(prevBlock.roles.size() - 1);
                    TimelineRoleRecord nextRole = nextBlock.roles.get(0);

                    String explanation = "Timeline gap of " + formatDuration(gapMonths) + " between "
                            + prevRole.getCompanyName() + " and " + nextRole.getCompanyName();

                    gaps.add(TimelineGapRecord.builder()
                            .prevRoleRecordId(prevRole.getRecordId())
                            .nextRoleRecordId(nextRole.getRecordId())
                            .prevCompany(prevRole.getCompanyName())
                            .nextCompany(nextRole.getCompanyName())
                            .gapStart(gapStart)
                            .gapEnd(gapEnd)
                            .gapMonths(gapMonths)
                            .durationDisplay(formatDuration(gapMonths))
                            .explanation(explanation)
                            .build());
                }
            }
        }

        return gaps;
    }

    private boolean hasPartialRoleStatus(List<TimelineRoleRecord> roles) {
        return roles.stream().anyMatch(r ->
                r.getStatus() == TimelineCalculationStatus.INSUFFICIENT_PRECISION
                        || r.getStatus() == TimelineCalculationStatus.AMBIGUOUS_DATE
                        || r.getStatus() == TimelineCalculationStatus.PARTIALLY_CALCULATED);
    }

    public static String formatDuration(int months) {
        if (months <= 0) {
            return "0 mos";
        }
        int years = months / 12;
        int remainingMonths = months % 12;
        if (years == 0) {
            return remainingMonths == 1 ? "1 mo" : remainingMonths + " mos";
        }
        String yrStr = years == 1 ? "1 yr" : years + " yrs";
        if (remainingMonths == 0) {
            return yrStr;
        }
        String moStr = remainingMonths == 1 ? "1 mo" : remainingMonths + " mos";
        return yrStr + " " + moStr;
    }

    private static class MergedCoverageBlock {
        LocalDate startDate;
        LocalDate endDate;
        List<TimelineRoleRecord> roles;

        MergedCoverageBlock(LocalDate startDate, LocalDate endDate, List<TimelineRoleRecord> roles) {
            this.startDate = startDate;
            this.endDate = endDate;
            this.roles = roles;
        }
    }
}

