package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recommendation.dto.ApplicationNextStepDto;
import com.hyrrapp.modules.recommendation.dto.CandidateCareerInsightDto;
import com.hyrrapp.modules.recommendation.dto.CandidateNextActionDto;
import com.hyrrapp.modules.recommendation.enums.CandidateActionPriority;
import com.hyrrapp.modules.recommendation.enums.CandidateActionType;
import com.hyrrapp.modules.recommendation.service.CandidateCareerInsightsService;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserJobPreferenceRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Production implementation of CandidateCareerInsightsService (Module 31).
 * Generates transparent, deterministic career insights and next-best actions
 * strictly from verified candidate profile and recruitment data.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CandidateCareerInsightsServiceImpl implements CandidateCareerInsightsService {

    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserJobPreferenceRepository userJobPreferenceRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final JobOfferRepository jobOfferRepository;

    @Override
    @Transactional(readOnly = true)
    public List<CandidateCareerInsightDto> generateCareerInsights(Long candidateId) {
        if (candidateId == null) {
            return Collections.emptyList();
        }

        List<CandidateCareerInsightDto> insights = new ArrayList<>();
        Instant now = Instant.now();

        // 1. Profile Completeness Insight
        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(candidateId);
        List<String> missingProfileFields = new ArrayList<>();
        if (profileOpt.isEmpty()) {
            missingProfileFields.addAll(List.of("Headline", "Bio", "City", "Current Position"));
        } else {
            UserProfile p = profileOpt.get();
            if (!StringUtils.hasText(p.getHeadline())) missingProfileFields.add("Headline");
            if (!StringUtils.hasText(p.getAboutSummary())) missingProfileFields.add("Bio/Summary");
            if (!StringUtils.hasText(p.getCity())) missingProfileFields.add("City");
            if (!StringUtils.hasText(p.getCurrentPosition())) missingProfileFields.add("Current Position");
        }

        if (!missingProfileFields.isEmpty()) {
            insights.add(CandidateCareerInsightDto.builder()
                    .insightId("INSIGHT-PROFILE-" + candidateId)
                    .insightType("PROFILE_COMPLETENESS")
                    .title("Complete Your Professional Profile")
                    .explanation("Profiles with complete headlines, location, and summaries receive up to 3x more recruiter views.")
                    .suggestedAction("Update missing profile sections: " + String.join(", ", missingProfileFields))
                    .actionUrl("/app/user/profile")
                    .supportingData(Map.of("missingFields", missingProfileFields, "completenessScore", Math.max(20, 100 - (missingProfileFields.size() * 20))))
                    .createdAt(now)
                    .expiresAt(now.plus(7, ChronoUnit.DAYS))
                    .build());
        }

        // 2. Skill Inventory Insight
        List<UserSkill> skills = userSkillRepository.findByUserId(candidateId);
        if (skills.isEmpty()) {
            insights.add(CandidateCareerInsightDto.builder()
                    .insightId("INSIGHT-SKILLS-EMPTY-" + candidateId)
                    .insightType("SKILL_INVENTORY")
                    .title("Add Core Technical Skills")
                    .explanation("You currently have 0 skills registered on your profile. Adding verified skills unlocks automated job matching.")
                    .suggestedAction("Add at least 3-5 core technical or professional skills.")
                    .actionUrl("/app/user/skills")
                    .supportingData(Map.of("skillsCount", 0))
                    .createdAt(now)
                    .expiresAt(now.plus(14, ChronoUnit.DAYS))
                    .build());
        } else if (skills.size() < 3) {
            insights.add(CandidateCareerInsightDto.builder()
                    .insightId("INSIGHT-SKILLS-LOW-" + candidateId)
                    .insightType("SKILL_INVENTORY")
                    .title("Expand Your Skill Catalog")
                    .explanation(String.format("You have %d skill(s) listed. Highlighting complementary skills significantly improves job match relevance.", skills.size()))
                    .suggestedAction("Add secondary and complementary framework skills to reach at least 5 skills.")
                    .actionUrl("/app/user/skills")
                    .supportingData(Map.of("skillsCount", skills.size()))
                    .createdAt(now)
                    .expiresAt(now.plus(14, ChronoUnit.DAYS))
                    .build());
        }

        // 3. Work-Mode & Job Preference Insight
        Optional<UserJobPreference> prefOpt = userJobPreferenceRepository.findByUserId(candidateId);
        if (prefOpt.isEmpty() || prefOpt.get().getWorkModes() == null || prefOpt.get().getWorkModes().isEmpty()) {
            insights.add(CandidateCareerInsightDto.builder()
                    .insightId("INSIGHT-PREF-" + candidateId)
                    .insightType("CAREER_PREFERENCES")
                    .title("Specify Work-Mode and Relocation Preferences")
                    .explanation("Explicitly stating Remote, Hybrid, or On-site preferences prevents mismatched job recommendations.")
                    .suggestedAction("Configure job preference criteria in your settings.")
                    .actionUrl("/app/user/settings")
                    .supportingData(Collections.emptyMap())
                    .createdAt(now)
                    .expiresAt(now.plus(30, ChronoUnit.DAYS))
                    .build());
        }

        // 4. Pending Formal Offers Insight
        List<JobOffer> offers = jobOfferRepository.findByCandidateId(candidateId);
        for (JobOffer offer : offers) {
            if (offer.getStatus() == OfferStatus.EXTENDED || offer.getStatus() == OfferStatus.NEGOTIATION_IN_PROGRESS) {
                insights.add(CandidateCareerInsightDto.builder()
                        .insightId("INSIGHT-OFFER-" + offer.getId())
                        .insightType("PENDING_OFFER")
                        .title("Formal Job Offer Awaiting Response")
                        .explanation(String.format("You have a formal offer (#%d) of %s %s pending your decision.",
                                offer.getId(), offer.getCurrency(), offer.getBaseSalary()))
                        .suggestedAction("Review offer terms and submit your response before the expiration date.")
                        .actionUrl("/app/user/offers/" + offer.getId())
                        .supportingData(Map.of("offerId", offer.getId(), "salary", offer.getBaseSalary(), "currency", offer.getCurrency()))
                        .createdAt(now)
                        .expiresAt(now.plus(3, ChronoUnit.DAYS))
                        .build());
            }
        }

        // 5. Upcoming Interviews Insight
        List<Interview> upcomingInterviews = interviewRepository.findByApplicationUserIdAndStatusIn(
                candidateId,
                List.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED)
        );
        for (Interview interview : upcomingInterviews) {
            if (interview.getScheduledAt() != null && interview.getScheduledAt().isAfter(LocalDateTime.now())) {
                insights.add(CandidateCareerInsightDto.builder()
                        .insightId("INSIGHT-INTERVIEW-" + interview.getId())
                        .insightType("UPCOMING_INTERVIEW")
                        .title("Upcoming Interview Scheduled")
                        .explanation(String.format("You have an interview scheduled for %s. Review the job requisition and test your environment.",
                                interview.getScheduledAt()))
                        .suggestedAction("Access interview preparation materials and calendar invite.")
                        .actionUrl("/app/user/interviews/" + interview.getId())
                        .supportingData(Map.of("interviewId", interview.getId(), "scheduledAt", interview.getScheduledAt()))
                        .createdAt(now)
                        .expiresAt(now.plus(2, ChronoUnit.DAYS))
                        .build());
            }
        }

        return insights;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateNextActionDto> getCandidateNextActions(Long candidateId) {
        if (candidateId == null) {
            return Collections.emptyList();
        }

        List<CandidateNextActionDto> actions = new ArrayList<>();
        Instant now = Instant.now();

        // Rule 1: Respond to Pending Job Offer (URGENT)
        List<JobOffer> offers = jobOfferRepository.findByCandidateId(candidateId);
        for (JobOffer offer : offers) {
            if (offer.getStatus() == OfferStatus.EXTENDED || offer.getStatus() == OfferStatus.NEGOTIATION_IN_PROGRESS) {
                actions.add(CandidateNextActionDto.builder()
                        .actionId("ACT-OFFER-" + offer.getId())
                        .actionType(CandidateActionType.RESPOND_TO_OFFER)
                        .title("Respond to Formal Offer")
                        .description(String.format("Review compensation package (%s %s) and accept or decline.",
                                offer.getCurrency(), offer.getBaseSalary()))
                        .priority(CandidateActionPriority.URGENT)
                        .actionUrl("/app/user/offers/" + offer.getId())
                        .entityId(offer.getId())
                        .entityType("JOB_OFFER")
                        .deadline(offer.getExpirationDate() != null ? offer.getExpirationDate() : LocalDateTime.now().plusDays(3))
                        .reason("Pending offer requires explicit candidate acceptance before expiration.")
                        .generatedAt(now)
                        .build());
            }
        }

        // Rule 2: Review Upcoming Interview (HIGH)
        List<Interview> upcomingInterviews = interviewRepository.findByApplicationUserIdAndStatusIn(
                candidateId,
                List.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED)
        );
        for (Interview interview : upcomingInterviews) {
            if (interview.getScheduledAt() != null && interview.getScheduledAt().isAfter(LocalDateTime.now())) {
                actions.add(CandidateNextActionDto.builder()
                        .actionId("ACT-INTERVIEW-" + interview.getId())
                        .actionType(CandidateActionType.REVIEW_UPCOMING_INTERVIEW)
                        .title("Prepare for Upcoming Interview")
                        .description(String.format("Scheduled interview on %s. Review interview requirements and round instructions.",
                                interview.getScheduledAt()))
                        .priority(CandidateActionPriority.HIGH)
                        .actionUrl("/app/user/interviews/" + interview.getId())
                        .entityId(interview.getId())
                        .entityType("INTERVIEW")
                        .deadline(interview.getScheduledAt())
                        .reason("Interview scheduled in calendar requires candidate attendance.")
                        .generatedAt(now)
                        .build());
            }
        }

        // Rule 3: Complete Profile (MEDIUM)
        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(candidateId);
        if (profileOpt.isEmpty() || !StringUtils.hasText(profileOpt.get().getHeadline())) {
            actions.add(CandidateNextActionDto.builder()
                    .actionId("ACT-PROFILE-" + candidateId)
                    .actionType(CandidateActionType.COMPLETE_PROFILE)
                    .title("Complete Professional Headline")
                    .description("Add a concise headline describing your role and specialty to stand out to hiring teams.")
                    .priority(CandidateActionPriority.MEDIUM)
                    .actionUrl("/app/user/profile")
                    .entityId(candidateId)
                    .entityType("USER_PROFILE")
                    .deadline(LocalDateTime.now().plusDays(7))
                    .reason("Incomplete profile degrades automated match discovery.")
                    .generatedAt(now)
                    .build());
        }

        // Rule 4: Update Skills or Preferences (LOW)
        List<UserSkill> skills = userSkillRepository.findByUserId(candidateId);
        if (skills.size() < 3) {
            actions.add(CandidateNextActionDto.builder()
                    .actionId("ACT-SKILLS-" + candidateId)
                    .actionType(CandidateActionType.UPDATE_SKILLS_OR_PREFERENCES)
                    .title("Register Core Skills")
                    .description("List your top technical competencies to match with active requisitions.")
                    .priority(CandidateActionPriority.LOW)
                    .actionUrl("/app/user/skills")
                    .entityId(candidateId)
                    .entityType("USER_SKILLS")
                    .deadline(LocalDateTime.now().plusDays(14))
                    .reason("More skills provide clearer matching signals.")
                    .generatedAt(now)
                    .build());
        }

        // Sort by priority (URGENT > HIGH > MEDIUM > LOW)
        actions.sort(Comparator.comparing(CandidateNextActionDto::getPriority));
        return actions;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationNextStepDto> getApplicationNextSteps(Long candidateId) {
        if (candidateId == null) {
            return Collections.emptyList();
        }

        List<JobApplication> applications = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateId);
        List<ApplicationNextStepDto> nextSteps = new ArrayList<>();

        for (JobApplication app : applications) {
            String jobTitle = StringUtils.hasText(app.getJobTitle()) ? app.getJobTitle() : "Requisition #" + app.getJobId();
            String companyName = StringUtils.hasText(app.getCompanyName()) ? app.getCompanyName() : "Company #" + app.getCompanyId();

            String statusStr = app.getStatus() != null ? app.getStatus().name() : "SUBMITTED";

            // Check if there is an active offer for this application
            Optional<JobOffer> offerOpt = jobOfferRepository.findByApplicationId(app.getId());
            boolean hasActiveOffer = offerOpt.isPresent() &&
                    (offerOpt.get().getStatus() == OfferStatus.EXTENDED || offerOpt.get().getStatus() == OfferStatus.NEGOTIATION_IN_PROGRESS);

            // Check if there is an upcoming scheduled interview
            List<Interview> appInterviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(app.getId());
            Optional<Interview> upcomingInterview = appInterviews.stream()
                    .filter(i -> i.getStatus() == InterviewStatus.SCHEDULED || i.getStatus() == InterviewStatus.RESCHEDULED)
                    .filter(i -> i.getScheduledAt() != null && i.getScheduledAt().isAfter(LocalDateTime.now()))
                    .findFirst();

            CandidateActionPriority priority = CandidateActionPriority.LOW;
            String suggestedAction = "Application submitted. Awaiting recruiter review.";
            String guidanceNotes = "Recruiters typically review submissions within 3 to 5 business days.";

            if (hasActiveOffer) {
                priority = CandidateActionPriority.URGENT;
                suggestedAction = "Action Required: Review formal job offer terms and submit decision.";
                guidanceNotes = "Offer extended. Check compensation details and expiration date.";
            } else if (upcomingInterview.isPresent()) {
                priority = CandidateActionPriority.HIGH;
                suggestedAction = "Action Required: Review interview confirmation and round requirements.";
                guidanceNotes = "Scheduled interview at " + upcomingInterview.get().getScheduledAt();
            } else if ("REJECTED".equalsIgnoreCase(statusStr)) {
                priority = CandidateActionPriority.LOW;
                suggestedAction = "Application closed. Explore other active opportunities matching your profile.";
                guidanceNotes = "Check the job board for requisitions seeking similar skill profiles.";
            } else if ("HIRED".equalsIgnoreCase(statusStr) || "OFFER_ACCEPTED".equalsIgnoreCase(statusStr)) {
                priority = CandidateActionPriority.MEDIUM;
                suggestedAction = "Offer accepted! Prepare onboarding and verification documentation.";
                guidanceNotes = "The company's talent team will contact you with pre-boarding instructions.";
            } else if ("INTERVIEW".equalsIgnoreCase(statusStr) || "INTERVIEWING".equalsIgnoreCase(statusStr)) {
                priority = CandidateActionPriority.MEDIUM;
                suggestedAction = "Awaiting interview scheduling from the recruitment team.";
                guidanceNotes = "The hiring manager is reviewing available time slots.";
            }

            nextSteps.add(ApplicationNextStepDto.builder()
                    .applicationId(app.getId())
                    .jobId(app.getJobId())
                    .jobTitle(jobTitle)
                    .companyName(companyName)
                    .applicationStatus(statusStr)
                    .currentStageName(statusStr)
                    .suggestedAction(suggestedAction)
                    .priority(priority)
                    .guidanceNotes(guidanceNotes)
                    .interviewScheduledAt(upcomingInterview.map(Interview::getScheduledAt).orElse(null))
                    .offerExpiresAt(offerOpt.map(JobOffer::getExpirationDate).orElse(null))
                    .lastStatusUpdate(app.getUpdatedAt() != null ? app.getUpdatedAt() : app.getCreatedAt())
                    .actionUrl("/app/user/applications/" + app.getId())
                    .build());
        }

        return nextSteps;
    }
}

