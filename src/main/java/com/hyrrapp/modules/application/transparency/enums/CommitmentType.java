package com.hyrrapp.modules.application.transparency.enums;

import lombok.Getter;

@Getter
public enum CommitmentType {
    APPLICATION_SCREENING("Application Screening", "Initial review of qualifications and resume profile"),
    INTERVIEW_FEEDBACK("Interview Feedback", "Evaluation feedback and next steps following an interview loop"),
    FINAL_DECISION("Final Decision", "Final decision on candidate qualification and progression"),
    OFFER_DELIVERY("Offer Package Delivery", "Preparation and extension of formal employment offer terms"),
    GENERAL_UPDATE("Application Status Update", "General progress update on hiring cycle");

    private final String displayName;
    private final String description;

    CommitmentType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }
}

