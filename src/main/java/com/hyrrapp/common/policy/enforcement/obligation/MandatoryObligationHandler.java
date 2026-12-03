package com.hyrrapp.common.policy.enforcement.obligation;

import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementRequest;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ObligationOutcome;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.TrustedContext;

/**
 * Typed mandatory obligation handler (Module 40 Part H).
 * Arbitrary policy-provided executable code is strictly prohibited.
 */
public interface MandatoryObligationHandler {

    enum Phase {
        PRE_EXECUTION,
        POST_EXECUTION_OUTPUT
    }

    String obligationCode();

    Phase phase();

    ObligationOutcome execute(EnforcementRequest request, TrustedContext context);
}
