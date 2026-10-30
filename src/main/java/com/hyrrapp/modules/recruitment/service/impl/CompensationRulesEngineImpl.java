package com.hyrrapp.modules.recruitment.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.recruitment.dto.CompensationValidationResult;
import com.hyrrapp.modules.recruitment.service.CompensationRulesEngine;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompensationRulesEngineImpl implements CompensationRulesEngine {

    private final JobPostingRepository jobPostingRepository;

    private static final Set<String> SUPPORTED_CURRENCIES = Set.of(
            "USD", "INR", "EUR", "GBP", "CAD", "AUD", "SGD", "JPY", "CHF", "AED"
    );

    private static final Set<String> SUPPORTED_PAY_PERIODS = Set.of(
            "ANNUAL", "MONTHLY", "HOURLY", "WEEKLY", "BI_WEEKLY"
    );

    @Override
    public CompensationValidationResult validateCompensation(
            Long jobId,
            BigDecimal baseSalary,
            String currency,
            String payPeriod,
            BigDecimal variableCompensation,
            BigDecimal signOnBonus) {

        List<String> violations = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        // 1. Mandatory base salary check
        if (baseSalary == null) {
            violations.add("Base salary is required.");
        } else if (baseSalary.compareTo(BigDecimal.ZERO) <= 0) {
            violations.add("Base salary must be strictly greater than zero.");
        }

        // 2. Numeric non-negative checks
        BigDecimal effectiveVar = variableCompensation != null ? variableCompensation : BigDecimal.ZERO;
        if (effectiveVar.compareTo(BigDecimal.ZERO) < 0) {
            violations.add("Variable compensation cannot be negative.");
        }

        BigDecimal effectiveSignOn = signOnBonus != null ? signOnBonus : BigDecimal.ZERO;
        if (effectiveSignOn.compareTo(BigDecimal.ZERO) < 0) {
            violations.add("Sign-on bonus cannot be negative.");
        }

        // 3. Currency validation
        String normCurrency = currency != null ? currency.trim().toUpperCase() : "USD";
        if (!SUPPORTED_CURRENCIES.contains(normCurrency)) {
            violations.add("Currency '" + currency + "' is not supported. Supported currencies: " + SUPPORTED_CURRENCIES);
        }

        // 4. Pay period validation
        String normPayPeriod = payPeriod != null ? payPeriod.trim().toUpperCase() : "ANNUAL";
        if (!SUPPORTED_PAY_PERIODS.contains(normPayPeriod)) {
            violations.add("Pay period '" + payPeriod + "' is not supported. Supported: " + SUPPORTED_PAY_PERIODS);
        }

        // 5. Job posting range checks
        BigDecimal jobMin = null;
        BigDecimal jobMax = null;
        boolean outOfRange = false;

        if (jobId != null) {
            JobPosting job = jobPostingRepository.findById(jobId)
                    .orElseThrow(() -> new ResourceNotFoundException("JobPosting not found with id: " + jobId));

            jobMin = job.getSalaryMin();
            jobMax = job.getSalaryMax();
            String jobCurrency = job.getCurrency() != null ? job.getCurrency().trim().toUpperCase() : "INR";
            String jobPayPeriod = job.getPayPeriod() != null ? job.getPayPeriod().trim().toUpperCase() : "ANNUAL";

            // Check currency compatibility
            if (!normCurrency.equalsIgnoreCase(jobCurrency)) {
                warnings.add("Offer currency (" + normCurrency + ") differs from job posting currency (" + jobCurrency + "). Conversion may be required.");
            }

            // Check pay period compatibility
            if (!normPayPeriod.equalsIgnoreCase(jobPayPeriod)) {
                warnings.add("Offer pay period (" + normPayPeriod + ") differs from job posting pay period (" + jobPayPeriod + ").");
            }

            // Range checks if currency and pay period match
            if (baseSalary != null && normCurrency.equalsIgnoreCase(jobCurrency) && normPayPeriod.equalsIgnoreCase(jobPayPeriod)) {
                if (jobMin != null && baseSalary.compareTo(jobMin) < 0) {
                    outOfRange = true;
                    violations.add("Base salary " + baseSalary + " " + normCurrency + " is below the minimum job posting salary " + jobMin + " " + normCurrency + ".");
                }
                if (jobMax != null && baseSalary.compareTo(jobMax) > 0) {
                    outOfRange = true;
                    violations.add("Base salary " + baseSalary + " " + normCurrency + " exceeds the maximum job posting salary " + jobMax + " " + normCurrency + ".");
                }
            }
        }

        BigDecimal totalTargetCash = (baseSalary != null ? baseSalary : BigDecimal.ZERO)
                .add(effectiveVar)
                .add(effectiveSignOn);

        boolean requiresException = outOfRange;
        boolean isValid = violations.isEmpty();

        return CompensationValidationResult.builder()
                .isValid(isValid)
                .isOutOfRange(outOfRange)
                .proposedBaseSalary(baseSalary)
                .jobSalaryMin(jobMin)
                .jobSalaryMax(jobMax)
                .currency(normCurrency)
                .payPeriod(normPayPeriod)
                .totalTargetCash(totalTargetCash)
                .requiresCompensationException(requiresException)
                .warnings(warnings)
                .violations(violations)
                .build();
    }
}

