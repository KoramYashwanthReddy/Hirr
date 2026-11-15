package com.hyrrapp.modules.jobs.workplace;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 17 — Employment Type, Work Mode, Workplace Location & Working Conditions Integration Unit Tests")
class JobWorkplaceServiceTest {

    private JobWorkplaceServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new JobWorkplaceServiceImpl();
    }

    @Nested
    @DisplayName("1. Employment Type and Work Mode Resolution")
    class EmploymentAndWorkModeTests {

        @Test
        @DisplayName("Resolves Full-time Contract and Hybrid work mode correctly")
        void testContractHybridJob() {
            JobPosting job = JobPosting.builder()
                    .id(1L)
                    .title("Cloud Infrastructure Consultant")
                    .employmentType("CONTRACT")
                    .workMode("HYBRID")
                    .location("Bangalore, Karnataka, India")
                    .build();

            JobWorkplaceArrangementDto dto = service.resolveWorkplaceArrangement(job);

            assertThat(dto.getEmploymentType()).isEqualTo(EmploymentType.CONTRACT);
            assertThat(dto.getEmploymentTypeDisplay()).isEqualTo("Contract");
            assertThat(dto.getWorkMode()).isEqualTo(WorkMode.HYBRID);
            assertThat(dto.getWorkModeDisplay()).isEqualTo("Hybrid");
            assertThat(dto.getLocation().getCity()).isEqualTo("Bangalore");
            assertThat(dto.getLocation().getFormattedDisplay()).isEqualTo("Bangalore, Karnataka, India");
            assertThat(dto.getWorkingConditions().getHybridAttendance()).contains("2-3 days office attendance");
        }

        @Test
        @DisplayName("Resolves Remote job and identifies remote geographic eligibility")
        void testRemoteJobEligibility() {
            JobPosting job = JobPosting.builder()
                    .id(2L)
                    .title("Senior Security Analyst")
                    .employmentType("FULL_TIME")
                    .workMode("REMOTE")
                    .location("Hyderabad, India")
                    .build();

            JobWorkplaceArrangementDto dto = service.resolveWorkplaceArrangement(job);

            assertThat(dto.getWorkMode()).isEqualTo(WorkMode.REMOTE);
            assertThat(dto.getWorkModeDisplay()).isEqualTo("Remote");
            assertThat(dto.getLocation().getRemoteEligibility()).isEqualTo("India Only");
        }
    }

    @Nested
    @DisplayName("2. Validation & Business Rules")
    class ValidationTests {

        @Test
        @DisplayName("Onsite job missing physical location is strictly rejected")
        void testOnsiteMissingLocationRejected() {
            assertThatThrownBy(() -> service.validateWorkplaceArrangement("FULL_TIME", "ONSITE", ""))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Onsite jobs require a specific physical workplace location");
        }

        @Test
        @DisplayName("Unsupported employment type is rejected")
        void testUnsupportedEmploymentTypeRejected() {
            assertThatThrownBy(() -> service.validateWorkplaceArrangement("UNSUPPORTED_STATUS_XXX", "REMOTE", "Remote"))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        @DisplayName("Unsupported work mode is rejected")
        void testUnsupportedWorkModeRejected() {
            assertThatThrownBy(() -> service.validateWorkplaceArrangement("FULL_TIME", "METAVERSE_ONLY", "Remote"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Unsupported work mode");
        }
    }

    @Nested
    @DisplayName("3. Null & Fallback Handling")
    class NullHandlingTests {

        @Test
        @DisplayName("Null job produces safe default arrangement without throwing NPE")
        void testNullJobFallback() {
            JobWorkplaceArrangementDto dto = service.resolveWorkplaceArrangement(null);

            assertThat(dto.getEmploymentType()).isEqualTo(EmploymentType.FULL_TIME);
            assertThat(dto.getWorkMode()).isEqualTo(WorkMode.ONSITE);
            assertThat(dto.getPolicyVersion()).isEqualTo("v17.0-workplace-standard");
        }
    }
}

