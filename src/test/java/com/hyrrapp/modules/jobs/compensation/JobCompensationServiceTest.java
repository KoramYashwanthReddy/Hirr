package com.hyrrapp.modules.jobs.compensation;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 16 — Salary Disclosure, Compensation Range, Currency & Negotiability Standardization Unit Tests")
class JobCompensationServiceTest {

    private JobCompensationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new JobCompensationServiceImpl();
    }

    @Nested
    @DisplayName("1. Disclosed Compensation Formatting & Projection")
    class DisclosedCompensationTests {

        @Test
        @DisplayName("Annual INR salary range is formatted with high precision and currency symbol")
        void testAnnualInrRange() {
            JobPosting job = JobPosting.builder()
                    .id(1L)
                    .salaryMin(new BigDecimal("3500000"))
                    .salaryMax(new BigDecimal("5000000"))
                    .currency("INR")
                    .payPeriod("ANNUAL")
                    .isSalaryDisclosed(true)
                    .isSalaryNegotiable(true)
                    .compensationType("RANGE")
                    .build();

            JobCompensationDto dto = service.resolveCompensation(job, false);

            assertThat(dto.getDisclosureStatus()).isEqualTo(SalaryDisclosureStatus.DISCLOSED);
            assertThat(dto.getSalaryMin()).isEqualByComparingTo(new BigDecimal("3500000"));
            assertThat(dto.getSalaryMax()).isEqualByComparingTo(new BigDecimal("5000000"));
            assertThat(dto.getCurrency()).isEqualTo("INR");
            assertThat(dto.getPeriod()).isEqualTo(CompensationPeriod.ANNUAL);
            assertThat(dto.getNegotiability()).isEqualTo(CompensationNegotiability.NEGOTIABLE);
            assertThat(dto.getDisplayLabel()).isEqualTo("₹3,500,000 - ₹5,000,000 / yr");
            assertThat(dto.getIsMaskedForPublic()).isFalse();
        }

        @Test
        @DisplayName("Hourly USD single rate is correctly formatted with period suffix")
        void testHourlyUsdRate() {
            JobPosting job = JobPosting.builder()
                    .id(2L)
                    .salaryMin(new BigDecimal("75"))
                    .salaryMax(new BigDecimal("75"))
                    .currency("USD")
                    .payPeriod("HOUR")
                    .isSalaryDisclosed(true)
                    .build();

            JobCompensationDto dto = service.resolveCompensation(job, false);

            assertThat(dto.getDisclosureStatus()).isEqualTo(SalaryDisclosureStatus.DISCLOSED);
            assertThat(dto.getPeriod()).isEqualTo(CompensationPeriod.HOUR);
            assertThat(dto.getDisplayLabel()).isEqualTo("$75 / hr");
        }
    }

    @Nested
    @DisplayName("2. Confidential Compensation & Masking Rules")
    class ConfidentialCompensationTests {

        @Test
        @DisplayName("Public candidate receives masked label 'Salary not disclosed' without numeric range leakage")
        void testMaskedForPublicCandidate() {
            JobPosting job = JobPosting.builder()
                    .id(3L)
                    .salaryMin(new BigDecimal("8000000"))
                    .salaryMax(new BigDecimal("12000000"))
                    .currency("INR")
                    .isSalaryDisclosed(false) // Confidential
                    .build();

            JobCompensationDto dto = service.resolveCompensation(job, false); // canSeePrivateCompensation = false

            assertThat(dto.getDisclosureStatus()).isEqualTo(SalaryDisclosureStatus.NOT_DISCLOSED);
            assertThat(dto.getSalaryMin()).isNull();
            assertThat(dto.getSalaryMax()).isNull();
            assertThat(dto.getDisplayLabel()).isEqualTo("Salary not disclosed");
            assertThat(dto.getIsMaskedForPublic()).isTrue();
        }

        @Test
        @DisplayName("Hiring manager or Admin with canSeePrivateCompensation=true can view confidential salary bounds")
        void testVisibleToAuthorizedAdmin() {
            JobPosting job = JobPosting.builder()
                    .id(4L)
                    .salaryMin(new BigDecimal("8000000"))
                    .salaryMax(new BigDecimal("12000000"))
                    .currency("INR")
                    .isSalaryDisclosed(false)
                    .build();

            JobCompensationDto dto = service.resolveCompensation(job, true); // canSeePrivateCompensation = true

            assertThat(dto.getDisclosureStatus()).isEqualTo(SalaryDisclosureStatus.NOT_DISCLOSED);
            assertThat(dto.getSalaryMin()).isEqualByComparingTo(new BigDecimal("8000000"));
            assertThat(dto.getSalaryMax()).isEqualByComparingTo(new BigDecimal("12000000"));
            assertThat(dto.getIsMaskedForPublic()).isFalse();
        }
    }

    @Nested
    @DisplayName("3. Missing & Null Compensation Handling")
    class MissingCompensationTests {

        @Test
        @DisplayName("Job with no salary inputs returns NOT_PROVIDED without defaulting to zero")
        void testMissingSalaryNotZero() {
            JobPosting job = JobPosting.builder()
                    .id(5L)
                    .salaryMin(null)
                    .salaryMax(null)
                    .isSalaryDisclosed(true)
                    .build();

            JobCompensationDto dto = service.resolveCompensation(job, false);

            assertThat(dto.getDisclosureStatus()).isEqualTo(SalaryDisclosureStatus.NOT_PROVIDED);
            assertThat(dto.getSalaryMin()).isNull();
            assertThat(dto.getDisplayLabel()).isEqualTo("Salary information unavailable");
        }
    }

    @Nested
    @DisplayName("4. Server-Side Validation Rules")
    class ValidationTests {

        @Test
        @DisplayName("Negative salary bounds are strictly rejected")
        void testNegativeSalaryRejected() {
            assertThatThrownBy(() -> service.validateCompensation(
                    new BigDecimal("-100"),
                    new BigDecimal("50000"),
                    "USD", "ANNUAL", true))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Minimum compensation cannot be negative");
        }

        @Test
        @DisplayName("Min exceeding Max is strictly rejected")
        void testMinExceedingMaxRejected() {
            assertThatThrownBy(() -> service.validateCompensation(
                    new BigDecimal("80000"),
                    new BigDecimal("50000"),
                    "USD", "ANNUAL", true))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Minimum compensation cannot exceed maximum compensation");
        }

        @Test
        @DisplayName("Unsupported currency code is strictly rejected")
        void testUnsupportedCurrencyRejected() {
            assertThatThrownBy(() -> service.validateCompensation(
                    new BigDecimal("50000"),
                    new BigDecimal("80000"),
                    "XYZ", "ANNUAL", true))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Unsupported currency code");
        }
    }
}

