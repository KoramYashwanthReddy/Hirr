package com.hyrrapp.modules.recommendation.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Functional action categories for Recruiter Productivity & Hiring Action Recommendation Engine (Module 19).
 */
@Getter
public enum HiringActionCategory {

    APPLICATION_REVIEW("Application Review", "Unreviewed job applications awaiting initial screening or review."),
    INTERVIEW_FEEDBACK("Interview Feedback", "Completed interviews awaiting evaluation scorecard submission."),
    INTERVIEW_SCHEDULING("Interview Scheduling", "Candidates progressing to interview stage who require scheduling."),
    CANDIDATE_EVALUATION("Candidate Evaluation", "Post-interview evaluation decisions and stage progression."),
    CANDIDATE_FOLLOW_UP("Candidate Follow-up", "Communication follow-ups due after interviews or status updates."),
    JOB_POSTING_REVIEW("Job Requisition Review", "Active job postings nearing closing dates or lacking applicant flow."),
    WORKFLOW_BLOCKER("Workflow Blocker", "Hiring processes stalled by missing prerequisites or approvals."),
    RECRUITMENT_DEADLINE("Recruitment Deadline", "Imminent calendar interview or closing date requiring preparation."),
    OFFER_FOLLOW_UP("Offer Follow-up", "Formal candidate offers pending response or contract finalization."),
    GENERAL_HIRING_TASK("General Hiring Task", "Recruiter workspace task or pipeline coordination action.");

    private final String displayName;
    private final String description;

    HiringActionCategory(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    @JsonCreator
    public static HiringActionCategory fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (HiringActionCategory cat : HiringActionCategory.values()) {
            if (cat.name().equalsIgnoreCase(clean) || cat.displayName.equalsIgnoreCase(value.trim())) {
                return cat;
            }
        }
        throw new IllegalArgumentException("Unknown hiring action category: " + value +
                ". Permitted values: " + Arrays.toString(HiringActionCategory.values()));
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
