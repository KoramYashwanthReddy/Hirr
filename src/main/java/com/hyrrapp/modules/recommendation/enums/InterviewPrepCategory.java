package com.hyrrapp.modules.recommendation.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/**
 * Granular recommendation categories for Module 20:
 * Hiring Manager, Interview & Interview Preparation Recommendation Engine.
 */
@Getter
public enum InterviewPrepCategory {

    UPCOMING_INTERVIEW_PREPARATION("Upcoming Interview Preparation", "Preparation for scheduled upcoming interviews"),
    INTERVIEWER_PREPARATION("Interviewer Preparation", "Checklist and briefing review prior to panel execution"),
    CANDIDATE_PROFILE_REVIEW("Candidate Profile Review", "Review candidate background, past experience, and skills"),
    JOB_REQUIREMENTS_REVIEW("Job Requirements Review", "Align on role responsibilities, core skills, and criteria"),
    INTERVIEW_QUESTION_PREPARATION("Interview Question Preparation", "Approved question bank and competency prompts"),
    INTERVIEW_RUBRIC_REVIEW("Interview Rubric Review", "Evaluation scoring criteria and rating dimensions"),
    PENDING_INTERVIEW_FEEDBACK("Pending Interview Feedback", "Interviews completed awaiting evaluation submission"),
    INTERVIEW_FEEDBACK_DEADLINE("Interview Feedback Deadline", "Overdue evaluation submissions exceeding SLA windows"),
    INTERVIEW_RESCHEDULING_REVIEW("Interview Rescheduling Review", "Interviews with conflicts, cancellation, or rescheduled state"),
    HIRING_DECISION_REVIEW("Hiring Decision Review", "Applications with completed evaluations awaiting Hiring Manager decision"),
    INTERVIEW_WORKFLOW_BLOCKER("Interview Workflow Blocker", "Hiring stage blocked by missing evaluations or assignments"),
    INTERVIEW_FOLLOW_UP("Interview Follow-up", "Post-interview candidate updates or debrief coordination");

    private final String displayName;
    private final String description;

    InterviewPrepCategory(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    @JsonCreator
    public static InterviewPrepCategory fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (InterviewPrepCategory cat : values()) {
            if (cat.name().equalsIgnoreCase(clean) || cat.displayName.equalsIgnoreCase(value.trim())) {
                return cat;
            }
        }
        return null;
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
