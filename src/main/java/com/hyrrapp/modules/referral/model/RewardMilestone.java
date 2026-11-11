package com.hyrrapp.modules.referral.model;

/**
 * Authoritative recruitment lifecycle milestones at which referral rewards can qualify (Module 12).
 */
public enum RewardMilestone {
    QUALIFIED_REFERRAL("Qualified Referral Submission"),
    APPLICATION_SUBMITTED("Application Submitted to Vacancy"),
    INTERVIEW_SCHEDULED("Interview Scheduled with Candidate"),
    FIRST_INTERVIEW_COMPLETED("First Interview / Screen Completed"),
    INTERVIEW_COMPLETED("Interview Round Completed / Evaluated"),
    OFFER_ACCEPTED("Employment Offer Formally Accepted"),
    CANDIDATE_HIRED("Candidate Starts Employment (Day 1)"),
    RETENTION_PROBATION_COMPLETED("Post-Hire Retention Probation Completed");

    private final String description;

    RewardMilestone(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}

