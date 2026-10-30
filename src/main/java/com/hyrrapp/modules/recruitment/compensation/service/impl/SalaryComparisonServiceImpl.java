package com.hyrrapp.modules.recruitment.compensation.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.recruitment.compensation.dto.*;
import com.hyrrapp.modules.recruitment.compensation.entity.CandidateSavedComparison;
import com.hyrrapp.modules.recruitment.compensation.enums.*;
import com.hyrrapp.modules.recruitment.compensation.repository.CandidateSavedComparisonRepository;
import com.hyrrapp.modules.recruitment.compensation.service.SalaryComparisonService;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SalaryComparisonServiceImpl implements SalaryComparisonService {

    private final JobPostingRepository jobPostingRepository;
    private final JobOfferRepository jobOfferRepository;
    private final CandidateSavedComparisonRepository savedComparisonRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final Optional<SuperAdminAuditLogService> auditLogService;

    private static final BigDecimal HOURS_PER_YEAR = new BigDecimal("2080");
    private static final BigDecimal WEEKS_PER_YEAR = new BigDecimal("52");
    private static final BigDecimal BI_WEEKS_PER_YEAR = new BigDecimal("26");
    private static final BigDecimal MONTHS_PER_YEAR = new BigDecimal("12");

    // ─────────────────────────────────────────────────────────────────────────────
    // 1. ADVERTISED SALARY TRANSPARENCY
    // ─────────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public AdvertisedSalaryDetailDto getAdvertisedSalary(Long jobId) {
        if (jobId == null) {
            throw new BadRequestException("Job ID must not be null");
        }

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting not found with id: " + jobId));

        return buildAdvertisedSalaryDetail(job);
    }

    private AdvertisedSalaryDetailDto buildAdvertisedSalaryDetail(JobPosting job) {
        boolean isDisclosed = !Boolean.FALSE.equals(job.getIsSalaryDisclosed());
        String currency = job.getCurrency() != null ? job.getCurrency().toUpperCase() : "INR";
        CompensationPayPeriod payPeriod = CompensationPayPeriod.fromString(job.getPayPeriod());

        DataCompletenessLevel completeness;
        if (!isDisclosed) {
            completeness = DataCompletenessLevel.UNDISCLOSED;
        } else if (job.getSalaryMin() != null && job.getSalaryMax() != null) {
            completeness = DataCompletenessLevel.COMPLETE;
        } else if (job.getSalaryMin() != null || (job.getSalaryRange() != null && !job.getSalaryRange().isBlank())) {
            completeness = DataCompletenessLevel.PARTIAL;
        } else {
            completeness = DataCompletenessLevel.UNDISCLOSED;
        }

        List<CompensationComponentDto> components = new ArrayList<>();
        if (isDisclosed && (job.getSalaryMin() != null || job.getSalaryMax() != null)) {
            components.add(CompensationComponentDto.builder()
                    .category(CompensationComponentCategory.FIXED)
                    .name("Advertised Base Salary Range")
                    .amount(job.getSalaryMin())
                    .amountMax(job.getSalaryMax())
                    .formattedAmount(formatRange(currency, job.getSalaryMin(), job.getSalaryMax(), job.getPayPeriod()))
                    .currency(currency)
                    .payPeriod(job.getPayPeriod())
                    .isRecurring(true)
                    .isGuaranteed(true)
                    .isCash(true)
                    .conditions(Boolean.TRUE.equals(job.getIsSalaryNegotiable()) ? "Negotiable based on candidate qualifications" : "Standard fixed band")
                    .provenance(DataProvenanceType.EMPLOYER_PROVIDED)
                    .build());
        } else {
            components.add(CompensationComponentDto.builder()
                    .category(CompensationComponentCategory.FIXED)
                    .name("Advertised Base Salary")
                    .amount(null)
                    .amountMax(null)
                    .formattedAmount("Competitive / Undisclosed")
                    .currency(currency)
                    .payPeriod(job.getPayPeriod())
                    .isRecurring(true)
                    .isGuaranteed(false)
                    .isCash(true)
                    .conditions("Salary details not publicly disclosed by employer")
                    .provenance(DataProvenanceType.EMPLOYER_PROVIDED)
                    .build());
        }

        if (job.getBenefits() != null && !job.getBenefits().isBlank()) {
            components.add(CompensationComponentDto.builder()
                    .category(CompensationComponentCategory.BENEFITS_ALLOWANCES)
                    .name("Employer Benefits & Perks")
                    .formattedAmount(job.getBenefits())
                    .currency(currency)
                    .isRecurring(true)
                    .isGuaranteed(false)
                    .isCash(false)
                    .conditions("Subject to company benefit enrollment guidelines")
                    .provenance(DataProvenanceType.EMPLOYER_PROVIDED)
                    .build());
        }

        NormalizedCompensationDto normalized = null;
        if (isDisclosed && (job.getSalaryMin() != null || job.getSalaryMax() != null)) {
            normalized = calculateNormalization(job.getSalaryMin(), job.getSalaryMax(), payPeriod, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        return AdvertisedSalaryDetailDto.builder()
                .jobId(job.getId())
                .title(job.getTitle() != null ? job.getTitle() : "Untitled Position")
                .company(job.getCompany())
                .companyId(job.getCompanyId())
                .location(job.getLocation())
                .workMode(job.getWorkMode() != null ? job.getWorkMode() : "On-site")
                .employmentType(job.getEmploymentType())
                .currency(currency)
                .payPeriod(job.getPayPeriod() != null ? job.getPayPeriod() : "ANNUAL")
                .compensationType(job.getCompensationType() != null ? job.getCompensationType() : "RANGE")
                .salaryMin(isDisclosed ? job.getSalaryMin() : null)
                .salaryMax(isDisclosed ? job.getSalaryMax() : null)
                .salaryRangeFormatted(job.getFormattedSalary(isDisclosed))
                .isSalaryDisclosed(isDisclosed)
                .isSalaryNegotiable(Boolean.TRUE.equals(job.getIsSalaryNegotiable()))
                .benefits(job.getBenefits())
                .status(job.getStatus())
                .completeness(completeness)
                .components(components)
                .normalized(normalized)
                .publishedAt(job.getPublishedAt())
                .updatedAt(job.getUpdatedAt())
                .build();
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 2. PERSONAL OFFER COMPENSATION WORKSPACE
    // ─────────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public OfferCompensationDetailDto getCandidateOfferCompensation(Long offerId, String candidateEmail) {
        if (offerId == null) {
            throw new BadRequestException("Offer ID must not be null");
        }

        User candidate = resolveCandidate(candidateEmail);
        JobOffer offer = jobOfferRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        validateOfferOwnership(offer, candidate);

        return buildOfferCompensationDetail(offer);
    }

    private OfferCompensationDetailDto buildOfferCompensationDetail(JobOffer offer) {
        String currency = offer.getCurrency() != null ? offer.getCurrency().toUpperCase() : "USD";
        CompensationPayPeriod payPeriod = CompensationPayPeriod.fromString(offer.getPayPeriod());

        List<CompensationComponentDto> components = new ArrayList<>();

        // Base salary
        if (offer.getBaseSalary() != null) {
            components.add(CompensationComponentDto.builder()
                    .category(CompensationComponentCategory.FIXED)
                    .name("Contractual Base Salary")
                    .amount(offer.getBaseSalary())
                    .amountMax(offer.getBaseSalary())
                    .formattedAmount(formatCurrency(currency, offer.getBaseSalary()) + " / " + formatPeriodName(offer.getPayPeriod()))
                    .currency(currency)
                    .payPeriod(offer.getPayPeriod())
                    .isRecurring(true)
                    .isGuaranteed(true)
                    .isCash(true)
                    .conditions("Guaranteed fixed contractual base compensation")
                    .provenance(DataProvenanceType.EMPLOYER_PROVIDED)
                    .build());
        }

        // Variable compensation
        if (offer.getVariableCompensation() != null && offer.getVariableCompensation().compareTo(BigDecimal.ZERO) > 0) {
            components.add(CompensationComponentDto.builder()
                    .category(CompensationComponentCategory.VARIABLE)
                    .name("Variable Incentive / Performance Bonus")
                    .amount(offer.getVariableCompensation())
                    .formattedAmount(formatCurrency(currency, offer.getVariableCompensation()) + " / annual target")
                    .currency(currency)
                    .payPeriod("ANNUAL")
                    .isRecurring(true)
                    .isGuaranteed(false)
                    .isCash(true)
                    .conditions("Contingent on individual goals and corporate performance metrics")
                    .provenance(DataProvenanceType.EMPLOYER_PROVIDED)
                    .build());
        }

        // One-time sign-on bonus
        if (offer.getSignOnBonus() != null && offer.getSignOnBonus().compareTo(BigDecimal.ZERO) > 0) {
            components.add(CompensationComponentDto.builder()
                    .category(CompensationComponentCategory.ONE_TIME)
                    .name("Signing / Relocation Bonus")
                    .amount(offer.getSignOnBonus())
                    .formattedAmount(formatCurrency(currency, offer.getSignOnBonus()))
                    .currency(currency)
                    .isRecurring(false)
                    .isGuaranteed(true)
                    .isCash(true)
                    .conditions("One-time payment upon joining; subject to clawback if departure occurs within 12 months")
                    .provenance(DataProvenanceType.EMPLOYER_PROVIDED)
                    .build());
        }

        // Equity
        if (offer.getEquityGrantDetails() != null && !offer.getEquityGrantDetails().isBlank()) {
            components.add(CompensationComponentDto.builder()
                    .category(CompensationComponentCategory.EQUITY)
                    .name("Equity / Stock Award")
                    .formattedAmount(offer.getEquityGrantDetails())
                    .currency(currency)
                    .isRecurring(false)
                    .isGuaranteed(false)
                    .isCash(false)
                    .conditions("Subject to board approval and standard 4-year vesting schedule with 1-year cliff")
                    .provenance(DataProvenanceType.EMPLOYER_PROVIDED)
                    .build());
        }

        // Benefits
        if (offer.getBenefitsSummary() != null && !offer.getBenefitsSummary().isBlank()) {
            components.add(CompensationComponentDto.builder()
                    .category(CompensationComponentCategory.BENEFITS_ALLOWANCES)
                    .name("Benefits Package")
                    .formattedAmount(offer.getBenefitsSummary())
                    .currency(currency)
                    .isRecurring(true)
                    .isGuaranteed(true)
                    .isCash(false)
                    .conditions("Health, dental, retirement contribution, and wellness allowances")
                    .provenance(DataProvenanceType.EMPLOYER_PROVIDED)
                    .build());
        }

        NormalizedCompensationDto normalized = calculateNormalization(
                offer.getBaseSalary(),
                offer.getBaseSalary(),
                payPeriod,
                offer.getSignOnBonus(),
                offer.getVariableCompensation()
        );

        // Resolve job title
        String jobTitle = "Employment Offer";
        if (offer.getJobId() != null) {
            Optional<JobPosting> jobOpt = jobPostingRepository.findById(offer.getJobId());
            if (jobOpt.isPresent() && jobOpt.get().getTitle() != null) {
                jobTitle = jobOpt.get().getTitle();
            }
        }

        return OfferCompensationDetailDto.builder()
                .offerId(offer.getId())
                .applicationId(offer.getApplicationId())
                .jobId(offer.getJobId())
                .jobTitle(jobTitle)
                .companyId(offer.getCompanyId())
                .candidateId(offer.getCandidateId())
                .status(offer.getStatus())
                .currency(currency)
                .payPeriod(offer.getPayPeriod())
                .baseSalary(offer.getBaseSalary())
                .variableCompensation(offer.getVariableCompensation())
                .signOnBonus(offer.getSignOnBonus())
                .equityGrantDetails(offer.getEquityGrantDetails())
                .benefitsSummary(offer.getBenefitsSummary())
                .specialConditions(offer.getSpecialConditions())
                .employmentType(offer.getEmploymentType())
                .proposedStartDate(offer.getProposedStartDate())
                .expirationDate(offer.getExpirationDate())
                .isExpired(offer.isExpired())
                .completeness(offer.getBaseSalary() != null ? DataCompletenessLevel.COMPLETE : DataCompletenessLevel.PARTIAL)
                .components(components)
                .normalized(normalized)
                .createdAt(offer.getCreatedAt())
                .updatedAt(offer.getUpdatedAt())
                .build();
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 3. SIDE-BY-SIDE COMPENSATION COMPARISON
    // ─────────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public CompensationComparisonMatrixDto compareCompensation(
            List<ComparisonItemReference> items,
            String comparisonTitle,
            String notes,
            String candidateEmail) {

        if (items == null || items.isEmpty()) {
            throw new BadRequestException("At least one compensation item reference is required for comparison");
        }
        if (items.size() > 6) {
            throw new BadRequestException("A maximum of 6 records can be compared side-by-side");
        }

        User candidate = resolveCandidate(candidateEmail);
        List<CompensationComparisonItemDto> comparisonItems = new ArrayList<>();
        Set<String> distinctCurrencies = new HashSet<>();

        for (ComparisonItemReference ref : items) {
            if (ref == null || ref.getSourceType() == null || ref.getSourceId() == null) {
                continue;
            }

            if (ref.getSourceType() == CompensationSourceType.JOB_ADVERTISEMENT) {
                JobPosting job = jobPostingRepository.findById(ref.getSourceId())
                        .orElseThrow(() -> new ResourceNotFoundException("JobPosting not found with id: " + ref.getSourceId()));
                AdvertisedSalaryDetailDto jobDetail = buildAdvertisedSalaryDetail(job);

                distinctCurrencies.add(jobDetail.getCurrency());
                comparisonItems.add(CompensationComparisonItemDto.builder()
                        .sourceType(CompensationSourceType.JOB_ADVERTISEMENT)
                        .sourceId(job.getId())
                        .sourceLabel("Employer Advertised Range")
                        .title(job.getTitle() != null ? job.getTitle() : "Untitled Position")
                        .companyName(job.getCompany())
                        .companyId(job.getCompanyId())
                        .currency(jobDetail.getCurrency())
                        .payPeriod(jobDetail.getPayPeriod())
                        .workArrangement(jobDetail.getWorkMode())
                        .employmentType(jobDetail.getEmploymentType())
                        .recordStatus(jobDetail.getStatus())
                        .completeness(jobDetail.getCompleteness())
                        .components(jobDetail.getComponents())
                        .normalized(jobDetail.getNormalized())
                        .nonCashBenefitsSummary(job.getBenefits())
                        .conditionsSummary(Boolean.TRUE.equals(job.getIsSalaryNegotiable()) ? "Negotiable compensation" : "Standard band")
                        .sourceUpdatedAt(job.getUpdatedAt())
                        .build());

            } else if (ref.getSourceType() == CompensationSourceType.PERSONAL_OFFER) {
                JobOffer offer = jobOfferRepository.findById(ref.getSourceId())
                        .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + ref.getSourceId()));

                validateOfferOwnership(offer, candidate);
                OfferCompensationDetailDto offerDetail = buildOfferCompensationDetail(offer);

                distinctCurrencies.add(offerDetail.getCurrency());
                comparisonItems.add(CompensationComparisonItemDto.builder()
                        .sourceType(CompensationSourceType.PERSONAL_OFFER)
                        .sourceId(offer.getId())
                        .sourceLabel("Personal Employment Offer")
                        .title(offerDetail.getJobTitle())
                        .companyName(offerDetail.getCompanyName() != null ? offerDetail.getCompanyName() : "Company #" + offer.getCompanyId())
                        .companyId(offer.getCompanyId())
                        .currency(offerDetail.getCurrency())
                        .payPeriod(offerDetail.getPayPeriod())
                        .workArrangement("Full-time")
                        .employmentType(offer.getEmploymentType())
                        .recordStatus(offer.getStatus().name() + (offer.isExpired() ? " (EXPIRED)" : ""))
                        .completeness(offerDetail.getCompleteness())
                        .components(offerDetail.getComponents())
                        .normalized(offerDetail.getNormalized())
                        .nonCashBenefitsSummary(offer.getBenefitsSummary())
                        .conditionsSummary(offer.getSpecialConditions() != null ? offer.getSpecialConditions() : "Standard employment terms")
                        .sourceUpdatedAt(offer.getUpdatedAt())
                        .build());
            }
        }

        boolean currenciesMatch = distinctCurrencies.size() <= 1;
        String primaryCurrency = distinctCurrencies.isEmpty() ? "INR" : distinctCurrencies.iterator().next();
        String crossCurrencyWarning = null;
        if (!currenciesMatch) {
            crossCurrencyWarning = "Notice: Selected compensation records use different currencies (" +
                    String.join(", ", distinctCurrencies) +
                    "). Direct numerical totals are not mathematically equivalent without live certified conversion rates.";
        }

        return CompensationComparisonMatrixDto.builder()
                .comparisonTitle(comparisonTitle != null && !comparisonTitle.isBlank() ? comparisonTitle.trim() : "Compensation Comparison")
                .candidateId(candidate != null ? candidate.getId() : null)
                .items(comparisonItems)
                .currenciesMatch(currenciesMatch)
                .primaryCurrency(primaryCurrency)
                .crossCurrencyWarning(crossCurrencyWarning)
                .notes(notes)
                .build();
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 4. SAVED COMPARISONS PERSISTENCE
    // ─────────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public SavedComparisonResponseDto saveComparison(SavedComparisonRequest request, String candidateEmail) {
        if (request == null) {
            throw new BadRequestException("Saved comparison payload is mandatory");
        }
        if (request.getTitle() == null || request.getTitle().trim().isEmpty()) {
            throw new BadRequestException("Comparison title is required");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new BadRequestException("At least one comparison item reference is required");
        }

        User candidate = resolveCandidate(candidateEmail);

        // Security check: Verify that any referenced personal offers belong strictly to this candidate
        for (ComparisonItemReference item : request.getItems()) {
            if (item.getSourceType() == CompensationSourceType.PERSONAL_OFFER) {
                JobOffer offer = jobOfferRepository.findById(item.getSourceId())
                        .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + item.getSourceId()));
                validateOfferOwnership(offer, candidate);
            }
        }

        String itemsJson;
        try {
            itemsJson = objectMapper.writeValueAsString(request.getItems());
        } catch (Exception ex) {
            throw new BadRequestException("Could not serialize comparison items references: " + ex.getMessage());
        }

        CandidateSavedComparison comparison = CandidateSavedComparison.builder()
                .candidateId(candidate.getId())
                .title(request.getTitle().trim())
                .notes(request.getNotes() != null ? request.getNotes().trim() : null)
                .itemsJson(itemsJson)
                .build();

        CandidateSavedComparison saved = savedComparisonRepository.save(comparison);
        log.info("Saved compensation comparison id={} created by candidateId={}", saved.getId(), candidate.getId());

        auditSafe("SALARY_COMPARISON_SAVED",
                "Candidate created saved comparison '" + saved.getTitle() + "' with " + request.getItems().size() + " items",
                "CANDIDATE_COMPARISON", saved.getId(), candidate.getEmail());

        return mapToSavedResponseDto(saved, candidate.getEmail());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SavedComparisonResponseDto> getSavedComparisons(String candidateEmail, Pageable pageable) {
        User candidate = resolveCandidate(candidateEmail);
        Page<CandidateSavedComparison> page = savedComparisonRepository.findByCandidateIdOrderByCreatedAtDesc(candidate.getId(), pageable);

        List<SavedComparisonResponseDto> dtos = page.getContent().stream()
                .map(sc -> mapToSavedResponseDto(sc, candidateEmail))
                .toList();

        return PageResponse.<SavedComparisonResponseDto>builder()
                .content(dtos)
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public SavedComparisonResponseDto getSavedComparison(Long id, String candidateEmail) {
        if (id == null) {
            throw new BadRequestException("Comparison ID must not be null");
        }

        User candidate = resolveCandidate(candidateEmail);
        CandidateSavedComparison comparison = savedComparisonRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Saved comparison not found with id: " + id));

        if (!comparison.getCandidateId().equals(candidate.getId())) {
            throw new UnauthorizedException("Access denied: saved comparison does not belong to authenticated candidate");
        }

        return mapToSavedResponseDto(comparison, candidateEmail);
    }

    @Override
    @Transactional
    public SavedComparisonResponseDto updateSavedComparison(Long id, SavedComparisonRequest request, String candidateEmail) {
        if (id == null) {
            throw new BadRequestException("Comparison ID must not be null");
        }
        if (request == null) {
            throw new BadRequestException("Update payload is mandatory");
        }

        User candidate = resolveCandidate(candidateEmail);
        CandidateSavedComparison comparison = savedComparisonRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Saved comparison not found with id: " + id));

        if (!comparison.getCandidateId().equals(candidate.getId())) {
            throw new UnauthorizedException("Access denied: saved comparison does not belong to authenticated candidate");
        }

        if (request.getTitle() != null && !request.getTitle().trim().isEmpty()) {
            comparison.setTitle(request.getTitle().trim());
        }
        if (request.getNotes() != null) {
            comparison.setNotes(request.getNotes().trim());
        }

        if (request.getItems() != null && !request.getItems().isEmpty()) {
            for (ComparisonItemReference item : request.getItems()) {
                if (item.getSourceType() == CompensationSourceType.PERSONAL_OFFER) {
                    JobOffer offer = jobOfferRepository.findById(item.getSourceId())
                            .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + item.getSourceId()));
                    validateOfferOwnership(offer, candidate);
                }
            }
            try {
                comparison.setItemsJson(objectMapper.writeValueAsString(request.getItems()));
            } catch (Exception ex) {
                throw new BadRequestException("Could not serialize comparison items references: " + ex.getMessage());
            }
        }

        comparison.setUpdatedAt(LocalDateTime.now());
        CandidateSavedComparison saved = savedComparisonRepository.save(comparison);

        return mapToSavedResponseDto(saved, candidateEmail);
    }

    @Override
    @Transactional
    public void deleteSavedComparison(Long id, String candidateEmail) {
        if (id == null) {
            throw new BadRequestException("Comparison ID must not be null");
        }

        User candidate = resolveCandidate(candidateEmail);
        CandidateSavedComparison comparison = savedComparisonRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Saved comparison not found with id: " + id));

        if (!comparison.getCandidateId().equals(candidate.getId())) {
            throw new UnauthorizedException("Access denied: saved comparison does not belong to authenticated candidate");
        }

        savedComparisonRepository.delete(comparison);
        log.info("Saved comparison id={} deleted by candidateId={}", id, candidate.getId());
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 5. NORMALIZATION & CALCULATION ENGINE
    // ─────────────────────────────────────────────────────────────────────────────

    private NormalizedCompensationDto calculateNormalization(
            BigDecimal baseMin,
            BigDecimal baseMax,
            CompensationPayPeriod payPeriod,
            BigDecimal oneTimeBonus,
            BigDecimal variableBonus) {

        BigDecimal safeOneTime = oneTimeBonus != null ? oneTimeBonus : BigDecimal.ZERO;
        BigDecimal safeVariable = variableBonus != null ? variableBonus : BigDecimal.ZERO;

        if (baseMin == null && baseMax == null) {
            return NormalizedCompensationDto.builder()
                    .payPeriod(payPeriod)
                    .isNormalized(false)
                    .normalizationBasis("Insufficient base compensation provided for annualized projection")
                    .assumptions(List.of("Compensation data is undisclosed or irregular"))
                    .build();
        }

        BigDecimal effectiveMin = baseMin != null ? baseMin : baseMax;
        BigDecimal effectiveMax = baseMax != null ? baseMax : baseMin;

        BigDecimal annualMin;
        BigDecimal annualMax;
        List<String> assumptions = new ArrayList<>();
        String basis;

        switch (payPeriod) {
            case HOURLY -> {
                annualMin = effectiveMin.multiply(HOURS_PER_YEAR);
                annualMax = effectiveMax.multiply(HOURS_PER_YEAR);
                basis = "Standard full-time basis (40 hours/week, 52 weeks = 2,080 hours/year)";
                assumptions.add("Hourly rate converted assuming 2,080 working hours annually. Overtime and shift differentials excluded.");
            }
            case WEEKLY -> {
                annualMin = effectiveMin.multiply(WEEKS_PER_YEAR);
                annualMax = effectiveMax.multiply(WEEKS_PER_YEAR);
                basis = "52 calendar weeks per year";
                assumptions.add("Weekly compensation annualized assuming 52 uninterrupted pay cycles.");
            }
            case BI_WEEKLY -> {
                annualMin = effectiveMin.multiply(BI_WEEKS_PER_YEAR);
                annualMax = effectiveMax.multiply(BI_WEEKS_PER_YEAR);
                basis = "26 bi-weekly pay periods per year";
                assumptions.add("Bi-weekly rate annualized across standard 26 pay disbursements.");
            }
            case MONTHLY -> {
                annualMin = effectiveMin.multiply(MONTHS_PER_YEAR);
                annualMax = effectiveMax.multiply(MONTHS_PER_YEAR);
                basis = "12 calendar months per year";
                assumptions.add("Monthly base compensation annualized across 12 calendar months.");
            }
            case ANNUAL -> {
                annualMin = effectiveMin;
                annualMax = effectiveMax;
                basis = "Direct annual salary";
                assumptions.add("Base salary is natively structured on an annual schedule.");
            }
            default -> {
                annualMin = effectiveMin;
                annualMax = effectiveMax;
                basis = "Contractual base rate";
                assumptions.add("Pay period basis not standardized; original rates preserved directly.");
            }
        }

        BigDecimal monthlyMin = annualMin.divide(MONTHS_PER_YEAR, 2, RoundingMode.HALF_UP);
        BigDecimal monthlyMax = annualMax.divide(MONTHS_PER_YEAR, 2, RoundingMode.HALF_UP);

        BigDecimal guaranteedAnnualCashMin = annualMin;
        BigDecimal guaranteedAnnualCashMax = annualMax;

        BigDecimal firstYearMin = guaranteedAnnualCashMin.add(safeOneTime);
        BigDecimal firstYearMax = guaranteedAnnualCashMax.add(safeOneTime).add(safeVariable);

        if (safeOneTime.compareTo(BigDecimal.ZERO) > 0) {
            assumptions.add("First-year estimated cash includes one-time joining/signing bonus. This does not recur in subsequent years.");
        }
        if (safeVariable.compareTo(BigDecimal.ZERO) > 0) {
            assumptions.add("First-year maximum cash includes variable bonus target. Actual payout depends on individual and company performance.");
        }
        assumptions.add("Non-cash benefits, health coverage, retirement match, and equity grants are excluded from cash totals.");

        return NormalizedCompensationDto.builder()
                .payPeriod(payPeriod)
                .annualBaseMin(annualMin.setScale(2, RoundingMode.HALF_UP))
                .annualBaseMax(annualMax.setScale(2, RoundingMode.HALF_UP))
                .monthlyEquivalentMin(monthlyMin)
                .monthlyEquivalentMax(monthlyMax)
                .guaranteedAnnualCashMin(guaranteedAnnualCashMin.setScale(2, RoundingMode.HALF_UP))
                .guaranteedAnnualCashMax(guaranteedAnnualCashMax.setScale(2, RoundingMode.HALF_UP))
                .firstYearEstimatedCashMin(firstYearMin.setScale(2, RoundingMode.HALF_UP))
                .firstYearEstimatedCashMax(firstYearMax.setScale(2, RoundingMode.HALF_UP))
                .isNormalized(true)
                .normalizationBasis(basis)
                .assumptions(assumptions)
                .build();
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 6. HELPER & SECURITY METHODS
    // ─────────────────────────────────────────────────────────────────────────────

    private User resolveCandidate(String candidateEmail) {
        if (candidateEmail == null || candidateEmail.isBlank()) {
            throw new UnauthorizedException("Candidate must be authenticated");
        }
        return userRepository.findByEmail(candidateEmail)
                .orElseThrow(() -> new UnauthorizedException("Candidate account not found: " + candidateEmail));
    }

    private void validateOfferOwnership(JobOffer offer, User candidate) {
        if (offer == null || candidate == null || !candidate.getId().equals(offer.getCandidateId())) {
            throw new UnauthorizedException("Access denied: Employment offer does not belong to authenticated candidate");
        }
    }

    private SavedComparisonResponseDto mapToSavedResponseDto(CandidateSavedComparison comparison, String candidateEmail) {
        List<ComparisonItemReference> items = new ArrayList<>();
        if (comparison.getItemsJson() != null && !comparison.getItemsJson().isBlank()) {
            try {
                items = objectMapper.readValue(comparison.getItemsJson(), new TypeReference<List<ComparisonItemReference>>() {});
            } catch (Exception ex) {
                log.warn("Failed to parse items JSON for saved comparison {}: {}", comparison.getId(), ex.getMessage());
            }
        }

        CompensationComparisonMatrixDto matrix = null;
        if (!items.isEmpty()) {
            try {
                matrix = compareCompensation(items, comparison.getTitle(), comparison.getNotes(), candidateEmail);
            } catch (Exception ex) {
                log.warn("Could not dynamically resolve comparison matrix for saved comparison {}: {}", comparison.getId(), ex.getMessage());
            }
        }

        return SavedComparisonResponseDto.builder()
                .id(comparison.getId())
                .candidateId(comparison.getCandidateId())
                .title(comparison.getTitle())
                .notes(comparison.getNotes())
                .items(items)
                .matrix(matrix)
                .createdAt(comparison.getCreatedAt())
                .updatedAt(comparison.getUpdatedAt())
                .build();
    }

    private String formatCurrency(String currency, BigDecimal amount) {
        if (amount == null) return "N/A";
        return String.format("%s %,.2f", currency != null ? currency : "USD", amount.doubleValue());
    }

    private String formatRange(String currency, BigDecimal min, BigDecimal max, String payPeriod) {
        String period = payPeriod != null ? " / " + payPeriod.toLowerCase() : "";
        if (min != null && max != null) {
            if (min.compareTo(max) == 0) {
                return String.format("%s %,.0f%s", currency, min.doubleValue(), period);
            }
            return String.format("%s %,.0f - %,.0f%s", currency, min.doubleValue(), max.doubleValue(), period);
        } else if (min != null) {
            return String.format("From %s %,.0f%s", currency, min.doubleValue(), period);
        }
        return "Undisclosed";
    }

    private String formatPeriodName(String period) {
        if (period == null) return "year";
        return period.toLowerCase();
    }

    private void auditSafe(String action, String details, String targetType, Long targetId, String actorEmail) {
        if (auditLogService.isEmpty()) return;
        try {
            auditLogService.get().logAction(
                    null,
                    actorEmail,
                    targetId,
                    null,
                    action,
                    details,
                    targetType,
                    AuditSeverity.LOW,
                    "SUCCESS",
                    null,
                    "{\"targetId\":" + targetId + ",\"action\":\"" + action + "\"}"
            );
        } catch (Exception ex) {
            log.warn("Failed to log audit event {}: {}", action, ex.getMessage());
        }
    }
}

