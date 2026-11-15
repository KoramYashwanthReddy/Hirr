package com.hyrrapp.modules.jobs.compensation;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Set;

/**
 * Production implementation of JobCompensationService for Module 16.
 */
@Slf4j
@Service
public class JobCompensationServiceImpl implements JobCompensationService {

    public static final String POLICY_VERSION = "v16.0-compensation-standard";
    private static final Set<String> SUPPORTED_CURRENCIES = Set.of("INR", "USD", "EUR", "GBP", "CAD", "AUD", "SGD");

    @Override
    public JobCompensationDto resolveCompensation(JobPosting job, boolean canSeePrivateCompensation) {
        if (job == null) {
            return JobCompensationDto.builder()
                    .disclosureStatus(SalaryDisclosureStatus.NOT_PROVIDED)
                    .displayLabel("Compensation information unavailable")
                    .policyVersion(POLICY_VERSION)
                    .build();
        }

        // 1. Determine Disclosure Status
        SalaryDisclosureStatus status;
        if (Boolean.FALSE.equals(job.getIsSalaryDisclosed())) {
            status = SalaryDisclosureStatus.NOT_DISCLOSED;
        } else if (job.getSalaryMin() == null && job.getSalaryMax() == null) {
            status = SalaryDisclosureStatus.NOT_PROVIDED;
        } else {
            status = SalaryDisclosureStatus.DISCLOSED;
        }

        // 2. Parse Period & Currency
        CompensationPeriod period = parsePeriod(job.getPayPeriod());
        String currency = (job.getCurrency() != null && !job.getCurrency().isBlank()) ? job.getCurrency().toUpperCase() : "INR";

        // 3. Negotiability
        CompensationNegotiability negotiability = CompensationNegotiability.NOT_SPECIFIED;
        if (Boolean.TRUE.equals(job.getIsSalaryNegotiable())) {
            negotiability = CompensationNegotiability.NEGOTIABLE;
        }

        // 4. Handle Masking for Public Candidates if NOT_DISCLOSED
        if (status == SalaryDisclosureStatus.NOT_DISCLOSED && !canSeePrivateCompensation) {
            String label = (negotiability == CompensationNegotiability.NEGOTIABLE) ? "Salary negotiable" : "Salary not disclosed";
            return JobCompensationDto.builder()
                    .jobId(job.getId())
                    .disclosureStatus(SalaryDisclosureStatus.NOT_DISCLOSED)
                    .currency(currency)
                    .period(period)
                    .compensationType(job.getCompensationType())
                    .negotiability(negotiability)
                    .displayLabel(label)
                    .isMaskedForPublic(true)
                    .policyVersion(POLICY_VERSION)
                    .build();
        }

        if (status == SalaryDisclosureStatus.NOT_PROVIDED) {
            String label = (negotiability == CompensationNegotiability.NEGOTIABLE) ? "Salary negotiable" : "Salary information unavailable";
            return JobCompensationDto.builder()
                    .jobId(job.getId())
                    .disclosureStatus(SalaryDisclosureStatus.NOT_PROVIDED)
                    .currency(currency)
                    .period(period)
                    .compensationType(job.getCompensationType())
                    .negotiability(negotiability)
                    .displayLabel(label)
                    .isMaskedForPublic(false)
                    .policyVersion(POLICY_VERSION)
                    .build();
        }

        // 5. Build Formatted Disclosed Label
        String label = formatCompensationRange(job.getSalaryMin(), job.getSalaryMax(), currency, period);

        return JobCompensationDto.builder()
                .jobId(job.getId())
                .disclosureStatus(status)
                .salaryMin(job.getSalaryMin())
                .salaryMax(job.getSalaryMax())
                .currency(currency)
                .period(period)
                .compensationType(job.getCompensationType() != null ? job.getCompensationType() : "RANGE")
                .negotiability(negotiability)
                .displayLabel(label)
                .isMaskedForPublic(false)
                .policyVersion(POLICY_VERSION)
                .build();
    }

    @Override
    public void validateCompensation(BigDecimal min, BigDecimal max, String currency, String period, Boolean isDisclosed) {
        if (Boolean.FALSE.equals(isDisclosed)) {
            // Legitimate non-disclosure; bounds may be null or omitted
            return;
        }

        if (min != null && min.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Minimum compensation cannot be negative");
        }
        if (max != null && max.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Maximum compensation cannot be negative");
        }
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw new BadRequestException("Minimum compensation cannot exceed maximum compensation");
        }
        if (currency != null && !currency.isBlank() && !SUPPORTED_CURRENCIES.contains(currency.toUpperCase())) {
            throw new BadRequestException("Unsupported currency code: " + currency);
        }
    }

    private CompensationPeriod parsePeriod(String payPeriod) {
        if (payPeriod == null || payPeriod.isBlank()) {
            return CompensationPeriod.ANNUAL;
        }
        try {
            return CompensationPeriod.valueOf(payPeriod.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return switch (payPeriod.trim().toUpperCase()) {
                case "YEAR", "YEARLY", "PER_ANNUM" -> CompensationPeriod.ANNUAL;
                case "MONTH", "MONTHLY" -> CompensationPeriod.MONTH;
                case "WEEK", "WEEKLY" -> CompensationPeriod.WEEK;
                case "DAY", "DAILY" -> CompensationPeriod.DAY;
                case "HOUR", "HOURLY" -> CompensationPeriod.HOUR;
                default -> CompensationPeriod.ANNUAL;
            };
        }
    }

    private String formatCompensationRange(BigDecimal min, BigDecimal max, String currency, CompensationPeriod period) {
        String symbol = getCurrencySymbol(currency);
        String periodSuffix = switch (period) {
            case HOUR -> "/ hr";
            case DAY -> "/ day";
            case WEEK -> "/ wk";
            case MONTH -> "/ mo";
            case ANNUAL -> "/ yr";
        };

        if (min != null && max != null) {
            if (min.compareTo(max) == 0) {
                return String.format("%s%s %s", symbol, formatNumber(min), periodSuffix);
            }
            return String.format("%s%s - %s%s %s", symbol, formatNumber(min), symbol, formatNumber(max), periodSuffix);
        } else if (min != null) {
            return String.format("From %s%s %s", symbol, formatNumber(min), periodSuffix);
        } else if (max != null) {
            return String.format("Up to %s%s %s", symbol, formatNumber(max), periodSuffix);
        }
        return "Competitive";
    }

    private String getCurrencySymbol(String currency) {
        return switch (currency.toUpperCase()) {
            case "INR" -> "₹";
            case "USD", "CAD", "AUD", "SGD" -> "$";
            case "EUR" -> "€";
            case "GBP" -> "£";
            default -> currency + " ";
        };
    }

    private String formatNumber(BigDecimal amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMaximumFractionDigits(0);
        return nf.format(amount);
    }
}

