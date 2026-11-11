package com.hyrrapp.modules.referral.model;

/**
 * Categorical fraud risk tier assigned by the deterministic scoring engine (Module 19).
 * High risk score is a risk signal, not proof of fraud.
 */
public enum RiskCategory {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL,
    INSUFFICIENT_DATA
}

