package com.hyrrapp.modules.integration.model;

/**
 * 8 sequential stages for Module 06 Universal Add Integration Wizard.
 */
public enum WizardStage {
    SELECT_PROVIDER(1, "Select Provider"),
    SELECT_SCOPE(2, "Select Ownership Scope"),
    REVIEW_REQUIREMENTS(3, "Review Requirements"),
    CONFIGURE_CONNECTION(4, "Configure Connection"),
    AUTHORIZE_PROVIDER(5, "Authorize Provider"),
    VALIDATE_CONNECTION(6, "Validate Connection"),
    REVIEW_CONFIRM(7, "Review & Confirm"),
    COMPLETE_SETUP(8, "Complete Setup");

    private final int stepNumber;
    private final String displayName;

    WizardStage(int stepNumber, String displayName) {
        this.stepNumber = stepNumber;
        this.displayName = displayName;
    }

    public int getStepNumber() {
        return stepNumber;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean canTransitionTo(WizardStage next) {
        if (next == null) return false;
        // Allows proceeding to next step, or going back to any previous step
        return next.stepNumber <= this.stepNumber + 1;
    }
}
