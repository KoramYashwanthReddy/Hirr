package com.hyrrapp.modules.recruitment.consistency.saga;

import com.hyrrapp.common.saga.*;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.entity.PreHireWorkflow;
import com.hyrrapp.modules.recruitment.enums.FinalHiringReadinessStatus;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.enums.PreHireWorkflowStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.recruitment.repository.PreHireWorkflowRepository;
import com.hyrrapp.modules.recruitment.service.RecruitmentCommunicationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Saga Orchestration Definition for the Recruitment Offer Acceptance to Onboarding Lifecycle (Module 31).
 *
 * Coordinates:
 * 1. Verification of authoritative candidate offer acceptance
 * 2. Idempotent staging of PreHireWorkflow prerequisite package
 * 3. Synchronization of candidate application pipeline state
 * 4. Dispatch of candidate onboarding notification (irreversible step)
 */
@Component
@Slf4j
public class RecruitmentOnboardingSagaDefinition implements SagaDefinition<RecruitmentOnboardingContext> {

    public static final String SAGA_TYPE = "RECRUITMENT_ONBOARDING_SAGA";

    private final JobOfferRepository jobOfferRepository;
    private final PreHireWorkflowRepository preHireWorkflowRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final RecruitmentCommunicationService communicationService;

    @Autowired
    public RecruitmentOnboardingSagaDefinition(JobOfferRepository jobOfferRepository,
                                                PreHireWorkflowRepository preHireWorkflowRepository,
                                                JobApplicationRepository jobApplicationRepository,
                                                @Autowired(required = false) RecruitmentCommunicationService communicationService) {
        this.jobOfferRepository = jobOfferRepository;
        this.preHireWorkflowRepository = preHireWorkflowRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.communicationService = communicationService;
    }

    @Override
    public String getSagaType() {
        return SAGA_TYPE;
    }

    @Override
    public int getVersion() {
        return 1;
    }

    @Override
    public Class<RecruitmentOnboardingContext> getContextClass() {
        return RecruitmentOnboardingContext.class;
    }

    @Override
    public List<SagaStep<RecruitmentOnboardingContext>> getSteps() {
        return List.of(
                new VerifyOfferAcceptanceStep(),
                new StagePreHirePrerequisitesStep(),
                new SynchronizeApplicationPipelineStep(),
                new DispatchOnboardingCommunicationsStep()
        );
    }

    // ==========================================
    // STEP 1: VERIFY OFFER ACCEPTANCE
    // ==========================================
    class VerifyOfferAcceptanceStep implements SagaStep<RecruitmentOnboardingContext> {

        @Override
        public String getStepName() {
            return "VERIFY_OFFER_ACCEPTANCE";
        }

        @Override
        public boolean isCompensatable() {
            return false;
        }

        @Override
        public SagaStepResult execute(String sagaId, RecruitmentOnboardingContext ctx) {
            log.info("[Saga: {}] Executing Step 1: VerifyOfferAcceptance for offer ID {}", sagaId, ctx.getOfferId());

            if (ctx.getOfferId() == null) {
                return SagaStepResult.fatal("Offer ID is required");
            }

            Optional<JobOffer> offerOpt = (ctx.getCompanyId() != null)
                    ? jobOfferRepository.findByIdAndCompanyId(ctx.getOfferId(), ctx.getCompanyId())
                    : jobOfferRepository.findById(ctx.getOfferId());

            if (offerOpt.isEmpty()) {
                return SagaStepResult.fatal("JobOffer not found with ID: " + ctx.getOfferId());
            }

            JobOffer offer = offerOpt.get();
            if (offer.getStatus() != OfferStatus.ACCEPTED) {
                return SagaStepResult.fatal("JobOffer ID " + ctx.getOfferId() + " is not in ACCEPTED state: " + offer.getStatus());
            }

            ctx.setApplicationId(offer.getApplicationId());
            ctx.setCandidateId(offer.getCandidateId());
            ctx.setOfferVersion(offer.getVersion() != null ? offer.getVersion().intValue() : 1);
            return SagaStepResult.success();
        }
    }

    // ==========================================
    // STEP 2: STAGE PRE-HIRE PREREQUISITES
    // ==========================================
    class StagePreHirePrerequisitesStep implements SagaStep<RecruitmentOnboardingContext> {

        @Override
        public String getStepName() {
            return "STAGE_PRE_HIRE_PREREQUISITES";
        }

        @Override
        public boolean isCompensatable() {
            return true;
        }

        @Override
        public SagaStepResult execute(String sagaId, RecruitmentOnboardingContext ctx) {
            log.info("[Saga: {}] Executing Step 2: StagePreHirePrerequisites for application ID {}", sagaId, ctx.getApplicationId());

            if (preHireWorkflowRepository.existsByApplicationId(ctx.getApplicationId())) {
                log.info("[Saga: {}] PreHireWorkflow already staged for application ID {}", sagaId, ctx.getApplicationId());
                preHireWorkflowRepository.findByApplicationId(ctx.getApplicationId())
                        .ifPresent(w -> ctx.setPreHireWorkflowId(w.getId()));
                return SagaStepResult.success();
            }

            PreHireWorkflow workflow = PreHireWorkflow.builder()
                    .companyId(ctx.getCompanyId() != null ? ctx.getCompanyId() : 1L)
                    .applicationId(ctx.getApplicationId())
                    .candidateId(ctx.getCandidateId() != null ? ctx.getCandidateId() : 1L)
                    .offerId(ctx.getOfferId())
                    .offerVersion(ctx.getOfferVersion() != null ? ctx.getOfferVersion() : 1)
                    .status(PreHireWorkflowStatus.INITIATED)
                    .readinessStatus(FinalHiringReadinessStatus.AWAITING_CANDIDATE_SUBMISSION)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            PreHireWorkflow saved = preHireWorkflowRepository.save(workflow);
            ctx.setPreHireWorkflowId(saved.getId());
            return SagaStepResult.success();
        }

        @Override
        public SagaCompensationResult compensate(String sagaId, RecruitmentOnboardingContext ctx) {
            log.warn("[Saga: {}] Compensating Step 2: StagePreHirePrerequisites for workflow ID {}", sagaId, ctx.getPreHireWorkflowId());
            if (ctx.getPreHireWorkflowId() != null) {
                preHireWorkflowRepository.findById(ctx.getPreHireWorkflowId()).ifPresent(workflow -> {
                    if (workflow.getStatus() == PreHireWorkflowStatus.INITIATED) {
                        workflow.setStatus(PreHireWorkflowStatus.CANCELLED);
                        preHireWorkflowRepository.save(workflow);
                        log.info("[Saga: {}] Successfully marked PreHireWorkflow [{}] as CANCELLED", sagaId, workflow.getId());
                    }
                });
            }
            return SagaCompensationResult.success();
        }
    }

    // ==========================================
    // STEP 3: SYNCHRONIZE APPLICATION PIPELINE
    // ==========================================
    class SynchronizeApplicationPipelineStep implements SagaStep<RecruitmentOnboardingContext> {

        @Override
        public String getStepName() {
            return "SYNCHRONIZE_APPLICATION_PIPELINE";
        }

        @Override
        public boolean isCompensatable() {
            return true;
        }

        @Override
        public SagaStepResult execute(String sagaId, RecruitmentOnboardingContext ctx) {
            log.info("[Saga: {}] Executing Step 3: SynchronizeApplicationPipeline for application ID {}", sagaId, ctx.getApplicationId());

            if (ctx.getApplicationId() == null) {
                return SagaStepResult.fatal("applicationId is missing");
            }

            Optional<JobApplication> appOpt = jobApplicationRepository.findById(ctx.getApplicationId());
            if (appOpt.isEmpty()) {
                return SagaStepResult.fatal("JobApplication not found with ID: " + ctx.getApplicationId());
            }

            JobApplication application = appOpt.get();
            if (application.getStatus() != ApplicationStatus.OFFER && application.getStatus() != ApplicationStatus.HIRED) {
                application.setStatus(ApplicationStatus.OFFER);
                application.setUpdatedAt(LocalDateTime.now());
                jobApplicationRepository.save(application);
                ctx.setApplicationStatusUpdated(true);
            }
            return SagaStepResult.success();
        }

        @Override
        public SagaCompensationResult compensate(String sagaId, RecruitmentOnboardingContext ctx) {
            log.warn("[Saga: {}] Compensating Step 3: SynchronizeApplicationPipeline for application ID {}", sagaId, ctx.getApplicationId());
            if (ctx.isApplicationStatusUpdated() && ctx.getApplicationId() != null) {
                jobApplicationRepository.findById(ctx.getApplicationId()).ifPresent(app -> {
                    if (app.getStatus() == ApplicationStatus.OFFER) {
                        app.setStatus(ApplicationStatus.SHORTLISTED);
                        jobApplicationRepository.save(app);
                        log.info("[Saga: {}] Reverted JobApplication [{}] status to SHORTLISTED", sagaId, app.getId());
                    }
                });
            }
            return SagaCompensationResult.success();
        }
    }

    // ==========================================
    // STEP 4: DISPATCH ONBOARDING COMMUNICATIONS
    // ==========================================
    class DispatchOnboardingCommunicationsStep implements SagaStep<RecruitmentOnboardingContext> {

        @Override
        public String getStepName() {
            return "DISPATCH_ONBOARDING_COMMUNICATIONS";
        }

        @Override
        public boolean isCompensatable() {
            return false; // Communication dispatch is irreversible!
        }

        @Override
        public SagaStepResult execute(String sagaId, RecruitmentOnboardingContext ctx) {
            log.info("[Saga: {}] Executing Step 4: DispatchOnboardingCommunications for application ID {}", sagaId, ctx.getApplicationId());

            if (communicationService != null && ctx.getApplicationId() != null) {
                try {
                    communicationService.handleApplicationStatusEvent(
                            ctx.getApplicationId(), null, "OFFER_ACCEPTED", "Saga automated onboarding dispatch"
                    );
                    ctx.setCommunicationSent(true);
                } catch (Exception ex) {
                    log.warn("[Saga: {}] Non-fatal communication dispatch error for application ID {}: {}",
                            sagaId, ctx.getApplicationId(), ex.getMessage());
                }
            }
            return SagaStepResult.success();
        }
    }
}

