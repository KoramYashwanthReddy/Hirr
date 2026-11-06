package com.hyrrapp.modules.resumeintelligence.timeline;

import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.timeline.engine.EmploymentDateParser;
import com.hyrrapp.modules.resumeintelligence.timeline.engine.EmploymentTimelineEngine;
import com.hyrrapp.modules.resumeintelligence.timeline.engine.EmploymentTimelineEngineImpl;
import com.hyrrapp.modules.resumeintelligence.timeline.enums.DatePrecision;
import com.hyrrapp.modules.resumeintelligence.timeline.enums.TimelineCalculationStatus;
import com.hyrrapp.modules.resumeintelligence.timeline.enums.TimelineOverallStatus;
import com.hyrrapp.modules.resumeintelligence.timeline.model.ParsedTimelineDate;
import com.hyrrapp.modules.resumeintelligence.timeline.model.ResumeEmploymentTimelineProfile;
import com.hyrrapp.modules.resumeintelligence.timeline.model.TimelineRoleRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Resume Intelligence Module 11 — Employment Timeline & Experience Intelligence Engine Tests")
class ResumeEmploymentTimelineEngineTest {

    private EmploymentDateParser dateParser;
    private EmploymentTimelineEngine timelineEngine;

    private final LocalDate fixedReferenceDate = LocalDate.of(2024, 1, 1);

    @BeforeEach
    void setUp() {
        dateParser = new EmploymentDateParser();
        timelineEngine = new EmploymentTimelineEngineImpl(dateParser);
    }

    @Nested
    @DisplayName("1. Deterministic Date Parsing & Precision Classification")
    class DateParsingTests {

        @Test
        @DisplayName("Parses ISO full dates (YYYY-MM-DD)")
        void testIsoFullDate() {
            ParsedTimelineDate result = dateParser.parseDate("2021-03-15", false, false, fixedReferenceDate);
            assertThat(result.getPrecision()).isEqualTo(DatePrecision.FULL_DATE);
            assertThat(result.getDate()).isEqualTo(LocalDate.of(2021, 3, 15));
            assertThat(result.isAmbiguous()).isFalse();
        }

        @Test
        @DisplayName("Parses Year-Month format (YYYY-MM and MM/YYYY)")
        void testYearMonthFormats() {
            ParsedTimelineDate r1 = dateParser.parseDate("2021-03", false, false, fixedReferenceDate);
            assertThat(r1.getPrecision()).isEqualTo(DatePrecision.YEAR_MONTH);
            assertThat(r1.getDate()).isEqualTo(LocalDate.of(2021, 3, 1));

            ParsedTimelineDate r2 = dateParser.parseDate("05/2022", false, false, fixedReferenceDate);
            assertThat(r2.getPrecision()).isEqualTo(DatePrecision.YEAR_MONTH);
            assertThat(r2.getDate()).isEqualTo(LocalDate.of(2022, 5, 1));
        }

        @Test
        @DisplayName("Parses named Month-Year formats (e.g. Jan 2020, December 2021)")
        void testNamedMonthYear() {
            ParsedTimelineDate r1 = dateParser.parseDate("Jan 2020", false, false, fixedReferenceDate);
            assertThat(r1.getPrecision()).isEqualTo(DatePrecision.YEAR_MONTH);
            assertThat(r1.getDate()).isEqualTo(LocalDate.of(2020, 1, 1));

            ParsedTimelineDate r2 = dateParser.parseDate("December 2021", false, false, fixedReferenceDate);
            assertThat(r2.getPrecision()).isEqualTo(DatePrecision.YEAR_MONTH);
            assertThat(r2.getDate()).isEqualTo(LocalDate.of(2021, 12, 1));
        }

        @Test
        @DisplayName("Parses Year-Only format with precision classification")
        void testYearOnlyFormat() {
            ParsedTimelineDate result = dateParser.parseDate("2019", false, false, fixedReferenceDate);
            assertThat(result.getPrecision()).isEqualTo(DatePrecision.YEAR_ONLY);
            assertThat(result.getDate()).isEqualTo(LocalDate.of(2019, 1, 1));
            assertThat(result.getValidationMessage()).contains("Year-only precision");
        }

        @Test
        @DisplayName("Resolves 'Present' / 'Current' indicators against calculation reference date")
        void testPresentIndicator() {
            ParsedTimelineDate r1 = dateParser.parseDate("Present", true, true, fixedReferenceDate);
            assertThat(r1.getPrecision()).isEqualTo(DatePrecision.PRESENT);
            assertThat(r1.getDate()).isEqualTo(fixedReferenceDate);
            assertThat(r1.isCurrent()).isTrue();

            ParsedTimelineDate r2 = dateParser.parseDate(null, true, true, fixedReferenceDate);
            assertThat(r2.getPrecision()).isEqualTo(DatePrecision.PRESENT);
            assertThat(r2.getDate()).isEqualTo(fixedReferenceDate);
            assertThat(r2.isCurrent()).isTrue();
        }

        @Test
        @DisplayName("Detects ambiguous dates (e.g. 03/04/2021 where both parts <= 12)")
        void testAmbiguousDate() {
            ParsedTimelineDate result = dateParser.parseDate("03/04/2021", false, false, fixedReferenceDate);
            assertThat(result.getPrecision()).isEqualTo(DatePrecision.AMBIGUOUS);
            assertThat(result.isAmbiguous()).isTrue();
            assertThat(result.getValidationMessage()).contains("Ambiguous date format");
        }

        @Test
        @DisplayName("Classifies missing and invalid dates")
        void testMissingAndInvalidDates() {
            ParsedTimelineDate missing = dateParser.parseDate("", false, false, fixedReferenceDate);
            assertThat(missing.getPrecision()).isEqualTo(DatePrecision.MISSING);

            ParsedTimelineDate invalid = dateParser.parseDate("NotADate", false, false, fixedReferenceDate);
            assertThat(invalid.getPrecision()).isEqualTo(DatePrecision.INVALID);
        }
    }

    @Nested
    @DisplayName("2. Role Duration & Half-Open Interval Calculations")
    class RoleDurationTests {

        @Test
        @DisplayName("Calculates half-open elapsed months: Jan 2021 to Dec 2021 = 11 months")
        void testJan2021ToDec2021() {
            ExtractedExperienceRecordDto role = ExtractedExperienceRecordDto.builder()
                    .recordId("rec-1")
                    .companyName("Acme Corp")
                    .jobTitle("Software Engineer")
                    .startDate("2021-01")
                    .endDate("2021-12")
                    .isCurrent(false)
                    .build();

            ResumeEmploymentTimelineProfile profile = timelineEngine.calculateTimeline(
                    1L, 100L, 10L, List.of(role), fixedReferenceDate
            );

            assertThat(profile.getRoles()).hasSize(1);
            TimelineRoleRecord rec = profile.getRoles().get(0);
            assertThat(rec.getDurationMonths()).isEqualTo(11);
            assertThat(rec.getDurationDisplay()).isEqualTo("11 mos");
            assertThat(rec.getStatus()).isEqualTo(TimelineCalculationStatus.CALCULATED);
        }

        @Test
        @DisplayName("Calculates half-open elapsed months: Jan 2021 to Jan 2022 = 12 months (1 yr)")
        void testJan2021ToJan2022() {
            ExtractedExperienceRecordDto role = ExtractedExperienceRecordDto.builder()
                    .recordId("rec-2")
                    .companyName("Beta Inc")
                    .jobTitle("Senior Engineer")
                    .startDate("2021-01")
                    .endDate("2022-01")
                    .isCurrent(false)
                    .build();

            ResumeEmploymentTimelineProfile profile = timelineEngine.calculateTimeline(
                    1L, 100L, 10L, List.of(role), fixedReferenceDate
            );

            TimelineRoleRecord rec = profile.getRoles().get(0);
            assertThat(rec.getDurationMonths()).isEqualTo(12);
            assertThat(rec.getDurationDisplay()).isEqualTo("1 yr");
        }

        @Test
        @DisplayName("Calculates active role to reference date")
        void testActiveRoleDuration() {
            // Start: Jan 2022, Reference: Jan 2024 -> 24 elapsed months (2 yrs)
            ExtractedExperienceRecordDto role = ExtractedExperienceRecordDto.builder()
                    .recordId("rec-active")
                    .companyName("Gamma LLC")
                    .jobTitle("Engineering Manager")
                    .startDate("2022-01")
                    .endDate(null)
                    .isCurrent(true)
                    .build();

            ResumeEmploymentTimelineProfile profile = timelineEngine.calculateTimeline(
                    1L, 100L, 10L, List.of(role), fixedReferenceDate
            );

            TimelineRoleRecord rec = profile.getRoles().get(0);
            assertThat(rec.getDurationMonths()).isEqualTo(24);
            assertThat(rec.getDurationDisplay()).isEqualTo("2 yrs");
            assertThat(rec.isCurrent()).isTrue();
        }

        @Test
        @DisplayName("Excludes inverted date ranges (start > end) with clear diagnostic status")
        void testInvertedDateRange() {
            ExtractedExperienceRecordDto role = ExtractedExperienceRecordDto.builder()
                    .recordId("rec-inverted")
                    .companyName("Broken Dates Corp")
                    .jobTitle("Intern")
                    .startDate("2023-01")
                    .endDate("2021-01")
                    .rawDateRange("2023 - 2021")
                    .isCurrent(false)
                    .build();

            ResumeEmploymentTimelineProfile profile = timelineEngine.calculateTimeline(
                    1L, 100L, 10L, List.of(role), fixedReferenceDate
            );

            assertThat(profile.getRoles()).isEmpty();
            assertThat(profile.getExcludedRoles()).hasSize(1);
            assertThat(profile.getExcludedRoles().get(0).getStatus()).isEqualTo(TimelineCalculationStatus.INVALID_RANGE);
            assertThat(profile.getStatus()).isEqualTo(TimelineOverallStatus.PARTIAL);
        }
    }

    @Nested
    @DisplayName("3. Overlapping Employment Detection")
    class OverlapDetectionTests {

        @Test
        @DisplayName("Identifies concurrent overlapping employments and computes intersection duration")
        void testConcurrentEmployments() {
            // Role A: Jan 2020 - Dec 2021 (23 elapsed months: [2020-01, 2021-12))
            // Role B: Jun 2021 - Jun 2022 (12 elapsed months: [2021-06, 2022-06))
            // Overlap: [2021-06, 2021-12) = 6 months
            ExtractedExperienceRecordDto roleA = ExtractedExperienceRecordDto.builder()
                    .recordId("role-a")
                    .companyName("Company A")
                    .jobTitle("Tech Lead")
                    .startDate("2020-01")
                    .endDate("2021-12")
                    .isCurrent(false)
                    .build();

            ExtractedExperienceRecordDto roleB = ExtractedExperienceRecordDto.builder()
                    .recordId("role-b")
                    .companyName("Company B")
                    .jobTitle("Advisory Consultant")
                    .startDate("2021-06")
                    .endDate("2022-06")
                    .isCurrent(false)
                    .build();

            ResumeEmploymentTimelineProfile profile = timelineEngine.calculateTimeline(
                    1L, 100L, 10L, List.of(roleA, roleB), fixedReferenceDate
            );

            assertThat(profile.getOverlaps()).hasSize(1);
            var overlap = profile.getOverlaps().get(0);
            assertThat(overlap.getOverlapMonths()).isEqualTo(6);
            assertThat(overlap.getDurationDisplay()).isEqualTo("6 mos");
            assertThat(overlap.getExplanation()).contains("Concurrent employment");
            assertThat(overlap.getExplanation()).contains("Tech Lead at Company A");
            assertThat(overlap.getExplanation()).contains("Advisory Consultant at Company B");
        }
    }

    @Nested
    @DisplayName("4. Overlap-Aware Timeline Gap Detection")
    class GapDetectionTests {

        @Test
        @DisplayName("Detects timeline gap between disjoint employment phases")
        void testDisjointGap() {
            // Role 1: Jan 2019 - Dec 2019 [2019-01, 2019-12)
            // Gap: Dec 2019 to Jul 2020 = 7 months
            // Role 2: Jul 2020 - Jul 2021 [2020-07, 2021-07)
            ExtractedExperienceRecordDto r1 = ExtractedExperienceRecordDto.builder()
                    .recordId("r1")
                    .companyName("Early Corp")
                    .jobTitle("Junior Dev")
                    .startDate("2019-01")
                    .endDate("2019-12")
                    .build();

            ExtractedExperienceRecordDto r2 = ExtractedExperienceRecordDto.builder()
                    .recordId("r2")
                    .companyName("Next Corp")
                    .jobTitle("Mid Dev")
                    .startDate("2020-07")
                    .endDate("2021-07")
                    .build();

            ResumeEmploymentTimelineProfile profile = timelineEngine.calculateTimeline(
                    1L, 100L, 10L, List.of(r1, r2), fixedReferenceDate
            );

            assertThat(profile.getGaps()).hasSize(1);
            var gap = profile.getGaps().get(0);
            assertThat(gap.getGapMonths()).isEqualTo(7);
            assertThat(gap.getDurationDisplay()).isEqualTo("7 mos");
            assertThat(gap.getPrevCompany()).isEqualTo("Early Corp");
            assertThat(gap.getNextCompany()).isEqualTo("Next Corp");
            assertThat(gap.getExplanation()).contains("Timeline gap of 7 mos");
        }

        @Test
        @DisplayName("Merges contiguous employments without generating artificial 0-month gaps")
        void testContiguousEmploymentsNoGap() {
            // Role 1 ends 2021-06-01, Role 2 starts 2021-06-01 (contiguous)
            ExtractedExperienceRecordDto r1 = ExtractedExperienceRecordDto.builder()
                    .recordId("r1")
                    .companyName("Firm One")
                    .jobTitle("Dev")
                    .startDate("2020-01")
                    .endDate("2021-06")
                    .build();

            ExtractedExperienceRecordDto r2 = ExtractedExperienceRecordDto.builder()
                    .recordId("r2")
                    .companyName("Firm Two")
                    .jobTitle("Dev")
                    .startDate("2021-06")
                    .endDate("2022-06")
                    .build();

            ResumeEmploymentTimelineProfile profile = timelineEngine.calculateTimeline(
                    1L, 100L, 10L, List.of(r1, r2), fixedReferenceDate
            );

            assertThat(profile.getGaps()).isEmpty();
            assertThat(profile.getDistinctDurationMonths()).isEqualTo(29); // 17 + 12 = 29 months continuous
        }

        @Test
        @DisplayName("Calculates gap correctly after merging concurrent jobs")
        void testOverlapAwareGapCalculation() {
            // Role 1: Jan 2018 - Dec 2019 [2018-01, 2019-12)
            // Role 2: Jun 2019 - Jun 2020 [2019-06, 2020-06) (overlaps Role 1)
            // Merged Block 1: [2018-01, 2020-06) (29 months distinct coverage)
            // Gap: 2020-06 to 2021-01 = 7 months
            // Role 3: Jan 2021 - Jan 2023 [2021-01, 2023-01) (24 months)
            ExtractedExperienceRecordDto r1 = ExtractedExperienceRecordDto.builder()
                    .recordId("r1")
                    .companyName("Co 1")
                    .jobTitle("Dev")
                    .startDate("2018-01")
                    .endDate("2019-12")
                    .build();

            ExtractedExperienceRecordDto r2 = ExtractedExperienceRecordDto.builder()
                    .recordId("r2")
                    .companyName("Co 2")
                    .jobTitle("Consultant")
                    .startDate("2019-06")
                    .endDate("2020-06")
                    .build();

            ExtractedExperienceRecordDto r3 = ExtractedExperienceRecordDto.builder()
                    .recordId("r3")
                    .companyName("Co 3")
                    .jobTitle("Manager")
                    .startDate("2021-01")
                    .endDate("2023-01")
                    .build();

            ResumeEmploymentTimelineProfile profile = timelineEngine.calculateTimeline(
                    1L, 100L, 10L, List.of(r1, r2, r3), fixedReferenceDate
            );

            // Should have 1 overlap between r1 and r2
            assertThat(profile.getOverlaps()).hasSize(1);
            // Should have exactly 1 gap between Merged Block 1 and Role 3
            assertThat(profile.getGaps()).hasSize(1);
            assertThat(profile.getGaps().get(0).getGapMonths()).isEqualTo(7);
            assertThat(profile.getGaps().get(0).getPrevCompany()).isEqualTo("Co 2");
            assertThat(profile.getGaps().get(0).getNextCompany()).isEqualTo("Co 3");
        }
    }

    @Nested
    @DisplayName("5. Aggregate Experience Intelligence: Gross vs Distinct")
    class AggregateExperienceTests {

        @Test
        @DisplayName("Gross duration sums all valid roles; distinct duration does not double-count overlaps")
        void testGrossVsDistinctCalculation() {
            // Role A: Jan 2020 - Jan 2022 = 24 months
            // Role B: Jan 2021 - Jan 2023 = 24 months
            // Gross: 24 + 24 = 48 months (4 yrs)
            // Union interval: [2020-01, 2023-01) = 36 months (3 yrs)
            ExtractedExperienceRecordDto rA = ExtractedExperienceRecordDto.builder()
                    .recordId("ra")
                    .companyName("Alpha")
                    .jobTitle("Lead")
                    .startDate("2020-01")
                    .endDate("2022-01")
                    .build();

            ExtractedExperienceRecordDto rB = ExtractedExperienceRecordDto.builder()
                    .recordId("rb")
                    .companyName("Beta")
                    .jobTitle("Consultant")
                    .startDate("2021-01")
                    .endDate("2023-01")
                    .build();

            ResumeEmploymentTimelineProfile profile = timelineEngine.calculateTimeline(
                    1L, 100L, 10L, List.of(rA, rB), fixedReferenceDate
            );

            assertThat(profile.getGrossDurationMonths()).isEqualTo(48);
            assertThat(profile.getGrossDurationDisplay()).isEqualTo("4 yrs");

            assertThat(profile.getDistinctDurationMonths()).isEqualTo(36);
            assertThat(profile.getDistinctDurationDisplay()).isEqualTo("3 yrs");

            assertThat(profile.getRolesCount()).isEqualTo(2);
            assertThat(profile.getOverlapsCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("Handles empty experience records gracefully with NO_RECORDS status")
        void testEmptyExperienceRecords() {
            ResumeEmploymentTimelineProfile profile = timelineEngine.calculateTimeline(
                    1L, 100L, 10L, Collections.emptyList(), fixedReferenceDate
            );

            assertThat(profile.getStatus()).isEqualTo(TimelineOverallStatus.NO_RECORDS);
            assertThat(profile.getGrossDurationMonths()).isEqualTo(0);
            assertThat(profile.getDistinctDurationMonths()).isEqualTo(0);
            assertThat(profile.getRoles()).isEmpty();
            assertThat(profile.getWarnings()).contains("No employment history records found to calculate timeline");
        }
    }
}

