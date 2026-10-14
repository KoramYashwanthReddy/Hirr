package com.hyrrapp.modules.featureflag.dto;

public enum EvaluationOutcome {
    ENABLED,
    DISABLED,
    NOT_TARGETED,
    ENTITLEMENT_REQUIRED,
    INVALID_CONTEXT
}
