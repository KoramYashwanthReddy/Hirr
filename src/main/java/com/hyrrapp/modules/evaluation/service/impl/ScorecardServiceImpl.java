package com.hyrrapp.modules.evaluation.service.impl;

import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.evaluation.dto.ScorecardCriterionDto;
import com.hyrrapp.modules.evaluation.dto.ScorecardRequest;
import com.hyrrapp.modules.evaluation.dto.ScorecardResponse;
import com.hyrrapp.modules.evaluation.entity.CompetencyCategory;
import com.hyrrapp.modules.evaluation.entity.Scorecard;
import com.hyrrapp.modules.evaluation.entity.ScorecardCriterion;
import com.hyrrapp.modules.evaluation.entity.ScorecardStatus;
import com.hyrrapp.modules.evaluation.repository.ScorecardCriterionRepository;
import com.hyrrapp.modules.evaluation.repository.ScorecardRepository;
import com.hyrrapp.modules.evaluation.service.ScorecardService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor(onConstructor_ = @Autowired)
@Slf4j
public class ScorecardServiceImpl implements ScorecardService {

    private final ScorecardRepository scorecardRepository;
    private final ScorecardCriterionRepository scorecardCriterionRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final EntitlementEvaluationService entitlementEvaluationService;

    public ScorecardServiceImpl(
            ScorecardRepository scorecardRepository,
            ScorecardCriterionRepository scorecardCriterionRepository
    ) {
        this(scorecardRepository, scorecardCriterionRepository, null, null);
    }

    private static final String FEATURE_STRUCTURED_SCORECARDS = "interview.evaluation.structured_scorecards";
    private static final String FEATURE_CUSTOM_TEMPLATES = "interview.evaluation.custom_templates";

    @Override
    @Transactional
    public ScorecardResponse createDraftScorecard(ScorecardRequest request, Long companyId, Long userId) {
        log.info("Creating draft scorecard '{}' for company ID {} by user {}", request.getTitle(), companyId, userId);

        if (companyId != null) {
            enforceFeatureAccess(companyId, FEATURE_STRUCTURED_SCORECARDS, "Structured Rubrics & Scorecards");
            if (Boolean.TRUE.equals(request.getIsCustom()) || request.getJobId() != null) {
                enforceFeatureAccess(companyId, FEATURE_CUSTOM_TEMPLATES, "Custom Evaluation Templates");
            }
        }

        if (scorecardRepository.existsByCompanyIdAndTitleAndVersion(companyId, request.getTitle(), 1)) {
            throw new DuplicateResourceException("Scorecard with title '" + request.getTitle() + "' already exists for this company");
        }

        boolean isCustom = Boolean.TRUE.equals(request.getIsCustom()) || request.getJobId() != null;

        Scorecard scorecard = Scorecard.builder()
                .companyId(companyId)
                .title(request.getTitle())
                .description(request.getDescription())
                .roundType(request.getRoundType())
                .jobId(request.getJobId())
                .isCustom(isCustom)
                .version(1)
                .status(ScorecardStatus.DRAFT)
                .createdByUserId(userId)
                .build();

        int order = 0;
        for (ScorecardCriterionDto cDto : request.getCriteria()) {
            validateCriterion(cDto);
            ScorecardCriterion criterion = ScorecardCriterion.builder()
                    .scorecard(scorecard)
                    .category(cDto.getCategory())
                    .name(cDto.getName())
                    .description(cDto.getDescription())
                    .ratingScaleMin(cDto.getRatingScaleMin() != null ? cDto.getRatingScaleMin() : 1)
                    .ratingScaleMax(cDto.getRatingScaleMax() != null ? cDto.getRatingScaleMax() : 5)
                    .evaluationGuidance(cDto.getEvaluationGuidance())
                    .isRequired(cDto.getIsRequired() != null ? cDto.getIsRequired() : true)
                    .requiresWrittenEvidence(cDto.getRequiresWrittenEvidence() != null ? cDto.getRequiresWrittenEvidence() : false)
                    .minEvidenceLength(cDto.getMinEvidenceLength() != null ? cDto.getMinEvidenceLength() : 0)
                    .sequenceOrder(cDto.getSequenceOrder() != null ? cDto.getSequenceOrder() : order++)
                    .weight(cDto.getWeight() != null ? cDto.getWeight() : new BigDecimal("1.00"))
                    .build();
            scorecard.addCriterion(criterion);
        }

        Scorecard saved = scorecardRepository.save(scorecard);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public ScorecardResponse updateDraftScorecard(Long scorecardId, ScorecardRequest request, Long companyId, Long userId) {
        Scorecard scorecard = scorecardRepository.findById(scorecardId)
                .orElseThrow(() -> new ResourceNotFoundException("Scorecard not found with id: " + scorecardId));

        validateOwnership(scorecard, companyId);

        if (scorecard.getStatus() != ScorecardStatus.DRAFT) {
            throw new IllegalStateException("Cannot edit a published or archived scorecard. Create a new version instead.");
        }

        scorecard.setTitle(request.getTitle());
        scorecard.setDescription(request.getDescription());
        scorecard.setRoundType(request.getRoundType());
        if (request.getJobId() != null) {
            scorecard.setJobId(request.getJobId());
        }
        if (request.getIsCustom() != null) {
            scorecard.setIsCustom(request.getIsCustom());
        }

        // Replace criteria safely
        scorecard.getCriteria().clear();
        int order = 0;
        for (ScorecardCriterionDto cDto : request.getCriteria()) {
            validateCriterion(cDto);
            ScorecardCriterion criterion = ScorecardCriterion.builder()
                    .scorecard(scorecard)
                    .category(cDto.getCategory())
                    .name(cDto.getName())
                    .description(cDto.getDescription())
                    .ratingScaleMin(cDto.getRatingScaleMin() != null ? cDto.getRatingScaleMin() : 1)
                    .ratingScaleMax(cDto.getRatingScaleMax() != null ? cDto.getRatingScaleMax() : 5)
                    .evaluationGuidance(cDto.getEvaluationGuidance())
                    .isRequired(cDto.getIsRequired() != null ? cDto.getIsRequired() : true)
                    .requiresWrittenEvidence(cDto.getRequiresWrittenEvidence() != null ? cDto.getRequiresWrittenEvidence() : false)
                    .minEvidenceLength(cDto.getMinEvidenceLength() != null ? cDto.getMinEvidenceLength() : 0)
                    .sequenceOrder(cDto.getSequenceOrder() != null ? cDto.getSequenceOrder() : order++)
                    .weight(cDto.getWeight() != null ? cDto.getWeight() : new BigDecimal("1.00"))
                    .build();
            scorecard.addCriterion(criterion);
        }

        Scorecard saved = scorecardRepository.save(scorecard);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public ScorecardResponse publishScorecard(Long scorecardId, Long companyId, Long userId) {
        Scorecard scorecard = scorecardRepository.findById(scorecardId)
                .orElseThrow(() -> new ResourceNotFoundException("Scorecard not found with id: " + scorecardId));

        validateOwnership(scorecard, companyId);

        if (scorecard.getCriteria().isEmpty()) {
            throw new IllegalStateException("Cannot publish a scorecard with no evaluation criteria");
        }

        scorecard.setStatus(ScorecardStatus.PUBLISHED);
        Scorecard saved = scorecardRepository.save(scorecard);
        log.info("Published scorecard ID {} version {} for company ID {}", saved.getId(), saved.getVersion(), companyId);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public ScorecardResponse archiveScorecard(Long scorecardId, Long companyId, Long userId) {
        Scorecard scorecard = scorecardRepository.findById(scorecardId)
                .orElseThrow(() -> new ResourceNotFoundException("Scorecard not found with id: " + scorecardId));

        validateOwnership(scorecard, companyId);
        scorecard.setStatus(ScorecardStatus.ARCHIVED);
        Scorecard saved = scorecardRepository.save(scorecard);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ScorecardResponse getScorecardById(Long scorecardId, Long companyId) {
        Scorecard scorecard = scorecardRepository.findById(scorecardId)
                .orElseThrow(() -> new ResourceNotFoundException("Scorecard not found with id: " + scorecardId));

        validateOwnership(scorecard, companyId);
        return mapToResponse(scorecard);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ScorecardResponse> listScorecards(Long companyId, ScorecardStatus status, InterviewRoundType roundType) {
        List<Scorecard> list = scorecardRepository.findByCompanyId(companyId);

        return list.stream()
                .filter(s -> status == null || s.getStatus() == status)
                .filter(s -> roundType == null || s.getRoundType() == roundType)
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public Scorecard getApplicableScorecardForInterview(Interview interview) {
        Long companyId = interview.getCompanyId();
        InterviewRoundType roundType = interview.getRound() != null
                ? mapInterviewRoundToType(interview.getRound())
                : InterviewRoundType.TECHNICAL;

        // 1. Try finding published scorecard for company and round type
        if (companyId != null) {
            Optional<Scorecard> companyScorecard = scorecardRepository
                    .findFirstByCompanyIdAndRoundTypeAndStatusOrderByVersionDesc(companyId, roundType, ScorecardStatus.PUBLISHED);
            if (companyScorecard.isPresent()) {
                return companyScorecard.get();
            }
        }

        // 2. Try finding global published default scorecard
        Optional<Scorecard> globalScorecard = scorecardRepository
                .findFirstByRoundTypeAndStatusAndCompanyIdIsNullOrderByVersionDesc(roundType, ScorecardStatus.PUBLISHED);
        if (globalScorecard.isPresent()) {
            return globalScorecard.get();
        }

        // 3. Auto-provision standard default scorecard for this round type
        return createDefaultScorecardForRoundType(roundType);
    }

    private Scorecard createDefaultScorecardForRoundType(InterviewRoundType roundType) {
        String title = "Standard " + formatEnumName(roundType) + " Scorecard";
        log.info("Generating standard default scorecard: {}", title);

        Scorecard scorecard = Scorecard.builder()
                .title(title)
                .description("Default structured evaluation rubric for " + formatEnumName(roundType) + " rounds")
                .roundType(roundType)
                .version(1)
                .status(ScorecardStatus.PUBLISHED)
                .build();

        List<ScorecardCriterion> criteria = new ArrayList<>();
        criteria.add(ScorecardCriterion.builder()
                .scorecard(scorecard)
                .category(CompetencyCategory.TECHNICAL_SKILLS)
                .name("Technical Knowledge & Problem Solving")
                .description("Demonstrates depth in core role technologies and algorithmic problem solving")
                .evaluationGuidance("1=Inadequate, 2=Below Bar, 3=Meets Standard, 4=Exceeds Bar, 5=Role Model")
                .isRequired(true)
                .requiresWrittenEvidence(true)
                .minEvidenceLength(20)
                .sequenceOrder(1)
                .weight(new BigDecimal("1.25"))
                .build());

        criteria.add(ScorecardCriterion.builder()
                .scorecard(scorecard)
                .category(CompetencyCategory.SYSTEM_DESIGN)
                .name("Architecture & System Design")
                .description("Ability to design scalable, resilient, and maintainable software architectures")
                .evaluationGuidance("Evaluates trade-off analysis, scalability, data modeling, and failure modes")
                .isRequired(false)
                .requiresWrittenEvidence(false)
                .sequenceOrder(2)
                .weight(new BigDecimal("1.00"))
                .build());

        criteria.add(ScorecardCriterion.builder()
                .scorecard(scorecard)
                .category(CompetencyCategory.COMMUNICATION)
                .name("Communication & Collaboration")
                .description("Articulates complex technical ideas clearly; actively listens and engages constructively")
                .evaluationGuidance("Evaluates clarity of explanation, active listening, and receptiveness to feedback")
                .isRequired(true)
                .requiresWrittenEvidence(false)
                .sequenceOrder(3)
                .weight(new BigDecimal("1.00"))
                .build());

        criteria.add(ScorecardCriterion.builder()
                .scorecard(scorecard)
                .category(CompetencyCategory.CULTURE_ADD)
                .name("Culture Add & Professionalism")
                .description("Demonstrates curiosity, growth mindset, ethical engineering, and ownership")
                .evaluationGuidance("Evaluates teamwork, adaptability, and positive culture contribution")
                .isRequired(true)
                .requiresWrittenEvidence(false)
                .sequenceOrder(4)
                .weight(new BigDecimal("0.75"))
                .build());

        scorecard.setCriteria(criteria);
        return scorecardRepository.save(scorecard);
    }

    private InterviewRoundType mapInterviewRoundToType(com.hyrrapp.modules.interview.entity.InterviewRound round) {
        return switch (round) {
            case HR -> InterviewRoundType.RECRUITER_SCREEN;
            case TECHNICAL -> InterviewRoundType.TECHNICAL;
            case MANAGERIAL -> InterviewRoundType.HIRING_MANAGER;
            case FINAL -> InterviewRoundType.FINAL;
            default -> InterviewRoundType.TECHNICAL;
        };
    }

    private String formatEnumName(Enum<?> e) {
        String name = e.name().replace('_', ' ').toLowerCase();
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private void validateCriterion(ScorecardCriterionDto cDto) {
        if (cDto.getRatingScaleMin() == null || cDto.getRatingScaleMax() == null) {
            throw new IllegalArgumentException("Rating scale min and max are required");
        }
        if (cDto.getRatingScaleMin() >= cDto.getRatingScaleMax()) {
            throw new IllegalArgumentException("Rating scale min must be strictly less than rating scale max");
        }
        if (Boolean.TRUE.equals(cDto.getRequiresWrittenEvidence()) && (cDto.getMinEvidenceLength() == null || cDto.getMinEvidenceLength() < 1)) {
            cDto.setMinEvidenceLength(20); // Default sensible 20 characters
        }
    }

    private void validateOwnership(Scorecard scorecard, Long companyId) {
        if (companyId != null && scorecard.getCompanyId() != null && !scorecard.getCompanyId().equals(companyId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to access scorecard from another company");
        }
    }

    private ScorecardResponse mapToResponse(Scorecard scorecard) {
        List<ScorecardCriterionDto> criteriaDtos = scorecard.getCriteria().stream()
                .map(c -> ScorecardCriterionDto.builder()
                        .id(c.getId())
                        .category(c.getCategory())
                        .name(c.getName())
                        .description(c.getDescription())
                        .ratingScaleMin(c.getRatingScaleMin())
                        .ratingScaleMax(c.getRatingScaleMax())
                        .evaluationGuidance(c.getEvaluationGuidance())
                        .isRequired(c.getIsRequired())
                        .requiresWrittenEvidence(c.getRequiresWrittenEvidence())
                        .minEvidenceLength(c.getMinEvidenceLength())
                        .sequenceOrder(c.getSequenceOrder())
                        .weight(c.getWeight())
                        .build())
                .collect(Collectors.toList());

        return ScorecardResponse.builder()
                .id(scorecard.getId())
                .companyId(scorecard.getCompanyId())
                .title(scorecard.getTitle())
                .description(scorecard.getDescription())
                .roundType(scorecard.getRoundType())
                .jobId(scorecard.getJobId())
                .isCustom(scorecard.getIsCustom())
                .version(scorecard.getVersion())
                .status(scorecard.getStatus())
                .createdByUserId(scorecard.getCreatedByUserId())
                .criteria(criteriaDtos)
                .createdAt(scorecard.getCreatedAt())
                .updatedAt(scorecard.getUpdatedAt())
                .build();
    }

    private void enforceFeatureAccess(Long companyId, String featureCode, String featureName) {
        if (billingAccountRepository != null && companyId != null) {
            Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findByCompanyId(companyId);
            if (accountOpt.isPresent()) {
                Long billingAccountId = accountOpt.get().getId();
                if (!entitlementEvaluationService.hasCapability(billingAccountId, featureCode)) {
                    throw new FeatureNotEntitledException(featureCode, billingAccountId,
                            "Company subscription is not entitled to " + featureName + " [" + featureCode + "]");
                }
            }
        }
    }
}
