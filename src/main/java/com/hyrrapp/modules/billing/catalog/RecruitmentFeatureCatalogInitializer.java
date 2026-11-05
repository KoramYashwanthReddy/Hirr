package com.hyrrapp.modules.billing.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class RecruitmentFeatureCatalogInitializer {

    private final FeatureCatalogEntryRepository catalogRepository;
    private final SubscriptionPlanRepository planRepository;
    private final ObjectMapper objectMapper;

    @PostConstruct
    public void initRecruitmentFeatures() {
        try {
            List<String> dynamicActivePlans = planRepository.findAll().stream()
                    .map(p -> p.getCode().toUpperCase())
                    .toList();

            ensureFeature(
                    "APPLICATION_PIPELINE",
                    "Application Pipeline & Collaborative Workflow",
                    "Custom multi-stage recruitment pipeline stages, candidate progress tracking, and collaborative hiring boards.",
                    FeatureCategory.APPLICATION_MANAGEMENT,
                    FeatureClassification.SUBSCRIPTION_CONTROLLED,
                    EntitlementType.BOOLEAN,
                    FeatureAudience.COMPANY,
                    List.of(),
                    List.of(),
                    "{\"type\":\"boolean\"}",
                    "{\"enabled\":true}",
                    dynamicActivePlans
            );

            ensureFeature(
                    "ADVANCED_SCREENING",
                    "Candidate Advanced Screening & Filtering",
                    "Automated candidate qualification screening, pre-interview filters, and custom rubric match assessment.",
                    FeatureCategory.SCREENING,
                    FeatureClassification.SUBSCRIPTION_CONTROLLED,
                    EntitlementType.BOOLEAN,
                    FeatureAudience.COMPANY,
                    List.of("APPLICATION_PIPELINE"),
                    List.of(),
                    "{\"type\":\"boolean\"}",
                    "{\"enabled\":false}",
                    dynamicActivePlans
            );

            ensureFeature(
                    "INTERVIEW_SCHEDULING",
                    "Interview Scheduling & Multi-Interviewer Calendar",
                    "Multi-interviewer calendar coordination, interview round booking, and automated candidate time slot invites.",
                    FeatureCategory.INTERVIEWS,
                    FeatureClassification.SUBSCRIPTION_CONTROLLED,
                    EntitlementType.BOOLEAN,
                    FeatureAudience.COMPANY,
                    List.of("APPLICATION_PIPELINE"),
                    List.of(),
                    "{\"type\":\"boolean\"}",
                    "{\"enabled\":false}",
                    dynamicActivePlans
            );

            ensureFeature(
                    "INTERVIEW_EVALUATION_SCORECARDS",
                    "Interview Evaluation Scorecards & Rubrics",
                    "Standardized interview evaluation rubrics, scorecard aggregation, and interviewer calibration feedback.",
                    FeatureCategory.EVALUATIONS,
                    FeatureClassification.SUBSCRIPTION_CONTROLLED,
                    EntitlementType.BOOLEAN,
                    FeatureAudience.COMPANY,
                    List.of("INTERVIEW_SCHEDULING"),
                    List.of(),
                    "{\"type\":\"boolean\"}",
                    "{\"enabled\":false}",
                    dynamicActivePlans
            );

            ensureFeature(
                    "HIRING_DECISION_WORKFLOW",
                    "Collaborative Hiring Decision & Consensus Workflow",
                    "Hiring committee deliberations, offer recommendation votes, and multi-stakeholder consensus approval gates.",
                    FeatureCategory.HIRING_DECISIONS,
                    FeatureClassification.SUBSCRIPTION_CONTROLLED,
                    EntitlementType.BOOLEAN,
                    FeatureAudience.COMPANY,
                    List.of("INTERVIEW_EVALUATION_SCORECARDS"),
                    List.of(),
                    "{\"type\":\"boolean\"}",
                    "{\"enabled\":false}",
                    dynamicActivePlans
            );

            ensureFeature(
                    "OFFER_MANAGEMENT",
                    "Offer Management & Electronic Signoff",
                    "Compensation proposal generation, multi-tier offer signoff approvals, and candidate letter dispatch.",
                    FeatureCategory.OFFERS,
                    FeatureClassification.SUBSCRIPTION_CONTROLLED,
                    EntitlementType.BOOLEAN,
                    FeatureAudience.COMPANY,
                    List.of("HIRING_DECISION_WORKFLOW"),
                    List.of(),
                    "{\"type\":\"boolean\"}",
                    "{\"enabled\":false}",
                    dynamicActivePlans
            );

            ensureFeature(
                    "CANDIDATE_RECRUITER_MESSAGING",
                    "Direct Candidate & Recruiter Messaging",
                    "Secure in-app direct messaging channel between recruiters, hiring managers, and active candidate applicants.",
                    FeatureCategory.COMMUNICATIONS,
                    FeatureClassification.SUBSCRIPTION_CONTROLLED,
                    EntitlementType.NUMERIC_LIMIT,
                    FeatureAudience.COMPANY,
                    List.of("APPLICATION_PIPELINE"),
                    List.of(),
                    "{\"type\":\"integer\",\"minimum\":0}",
                    "{\"limit\":50}",
                    dynamicActivePlans
            );

            ensureFeature(
                    "RECRUITMENT_ANALYTICS",
                    "Recruitment Pipeline & Velocity Analytics",
                    "Time-to-hire velocity tracking, pipeline stage conversion metrics, and hiring team efficiency analytics.",
                    FeatureCategory.RECRUITMENT_ANALYTICS,
                    FeatureClassification.SUBSCRIPTION_CONTROLLED,
                    EntitlementType.BOOLEAN,
                    FeatureAudience.COMPANY,
                    List.of("APPLICATION_PIPELINE"),
                    List.of(),
                    "{\"type\":\"boolean\"}",
                    "{\"enabled\":false}",
                    dynamicActivePlans
            );

            log.info("Initialized Canonical Recruitment Feature Catalog (Module 27).");
        } catch (Exception e) {
            log.error("Failed to initialize recruitment feature catalog: {}", e.getMessage(), e);
        }
    }

    private void ensureFeature(
            String key,
            String displayName,
            String description,
            FeatureCategory category,
            FeatureClassification classification,
            EntitlementType entitlementType,
            FeatureAudience audience,
            List<String> dependencies,
            List<String> incompatibilities,
            String configSchemaJson,
            String defaultConfigJson,
            List<String> supportedPlans
    ) throws Exception {
        if (catalogRepository.findByFeatureKey(key).isEmpty()) {
            FeatureCatalogEntryEntity entity = FeatureCatalogEntryEntity.builder()
                    .featureKey(key)
                    .displayName(displayName)
                    .description(description)
                    .category(category)
                    .classification(classification)
                    .entitlementType(entitlementType)
                    .audience(audience)
                    .dependenciesJson(objectMapper.writeValueAsString(dependencies))
                    .incompatibilitiesJson(objectMapper.writeValueAsString(incompatibilities))
                    .configSchemaJson(configSchemaJson)
                    .defaultConfigJson(defaultConfigJson)
                    .supportedPlansJson(objectMapper.writeValueAsString(supportedPlans))
                    .isMandatory(false)
                    .schemaVersion(1)
                    .status(FeatureStatus.ACTIVE)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
            catalogRepository.save(entity);
            log.info("Registered canonical recruitment feature: {} ({})", key, category);
        }
    }
}

