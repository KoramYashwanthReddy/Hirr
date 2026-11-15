package com.hyrrapp.modules.jobs.responsiveness.classification;

/**
 * Module 38: Canonical event classifications for recruiter responses.
 * Strictly separates meaningful candidate-facing responses from internal notes or automated notifications.
 */
public enum MeaningfulResponseEventType {
    STATUS_ADVANCEMENT("Application Status Advancement", true),
    DIRECT_COMMUNICATION("Direct Recruiter Message", true),
    INTERVIEW_INVITATION("Interview Scheduling Invitation", true),
    DECISION_COMMUNICATION("Final Hiring / Rejection Decision", true),
    NON_QUALIFYING("Internal / Automated / Non-Response Event", false);

    private final String description;
    private final boolean qualifiesAsResponse;

    MeaningfulResponseEventType(String description, boolean qualifiesAsResponse) {
        this.description = description;
        this.qualifiesAsResponse = qualifiesAsResponse;
    }

    public String getDescription() {
        return description;
    }

    public boolean isQualifiesAsResponse() {
        return qualifiesAsResponse;
    }
}

