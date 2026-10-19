package com.hyrrapp.modules.user.entity;

public enum ConsentType {
    TERMS_OF_SERVICE(true, "Terms of Service Agreement", "Essential contract for using HirrApp services"),
    PRIVACY_POLICY(true, "Privacy Policy Acknowledgment", "Essential notice explaining personal data processing"),
    MARKETING_COMMUNICATIONS(false, "Marketing Communications", "Receive marketing updates, newsletters, and partner offers"),
    PRODUCT_ANNOUNCEMENTS(false, "Product Updates & Announcements", "Receive notifications on new features, system updates, and tips"),
    ANALYTICS_PERSONALIZATION(false, "Analytics & Personalization", "Help improve HirrApp through telemetry and personalized recommendations"),
    RECRUITER_DISCOVERY(false, "Recruiter Discovery Signals", "Allow verified recruiters outside your network to discover your profile for relevant roles"),
    AI_MODEL_TRAINING(false, "AI Model Improvements", "Allow anonymized career trajectory insights to refine match algorithms");

    private final boolean mandatory;
    private final String displayName;
    private final String description;

    ConsentType(boolean mandatory, String displayName, String description) {
        this.mandatory = mandatory;
        this.displayName = displayName;
        this.description = description;
    }

    public boolean isMandatory() {
        return mandatory;
    }

    public boolean isWithdrawable() {
        return !mandatory;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
