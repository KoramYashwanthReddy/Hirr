package com.hyrrapp.modules.referral.interviewreward.model;

/**
 * Supported recruitment interview milestones that can potentially qualify for micro-rewards.
 */
public enum InterviewRewardMilestone {
    INTERVIEW_SCHEDULED("Interview Scheduled with Candidate"),
    FIRST_INTERVIEW_COMPLETED("First Interview or Screening Round Completed"),
    INTERVIEW_COMPLETED("Interview Round Completed and Evaluated");

    private final String description;

    InterviewRewardMilestone(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}

