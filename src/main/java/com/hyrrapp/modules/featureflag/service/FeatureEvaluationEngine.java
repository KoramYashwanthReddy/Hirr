package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.featureflag.dto.DiagnosticEvaluationRequest;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationContext;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationResult;

public interface FeatureEvaluationEngine {

    /**
     * Evaluates a feature key for the current authenticated user in the trusted runtime environment.
     * Derives subject ID, company ID, and role strictly from the SecurityContext.
     */
    boolean isEnabled(String featureKey);

    /**
     * Evaluates a feature key with explicit context (company, entitlement, etc.) in the trusted runtime environment.
     */
    boolean isEnabled(String featureKey, FeatureEvaluationContext context);

    /**
     * Authoritative, structured feature evaluation across the pipeline.
     */
    FeatureEvaluationResult evaluate(String featureKey, FeatureEvaluationContext context);

    /**
     * Diagnostic simulation for authorized Super Admins to inspect the evaluation pipeline.
     */
    FeatureEvaluationResult evaluateDiagnostic(DiagnosticEvaluationRequest request);

    /**
     * Clears all in-memory cached feature evaluation decisions, forcing fresh evaluation on next query.
     */
    void clearCache();

    /**
     * Returns the current number of cached feature evaluation entries.
     */
    int getCacheSize();
}
