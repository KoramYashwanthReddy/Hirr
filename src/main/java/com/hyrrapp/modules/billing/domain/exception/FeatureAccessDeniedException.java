package com.hyrrapp.modules.billing.domain.exception;

import lombok.Getter;

@Getter
public class FeatureAccessDeniedException extends RuntimeException {

    private final String featureKey;
    private final String denialCategory;
    private final String reasonCode;

    public FeatureAccessDeniedException(String featureKey, String denialCategory, String reasonCode, String message) {
        super(message);
        this.featureKey = featureKey;
        this.denialCategory = denialCategory;
        this.reasonCode = reasonCode;
    }
}
