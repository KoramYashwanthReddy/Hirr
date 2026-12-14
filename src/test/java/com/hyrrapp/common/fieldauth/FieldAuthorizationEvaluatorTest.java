package com.hyrrapp.common.fieldauth;

import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.hyrrapp.common.fieldauth.FieldAuthorizationModels.*;
import static org.junit.jupiter.api.Assertions.*;

class FieldAuthorizationEvaluatorTest {
    private final FieldDefinition email = new FieldDefinition("candidate", "email", Sensitivity.RESTRICTED,
            Ownership.SUBJECT, MaskingProfile.EMAIL, List.of(Operation.READ, Operation.EXPORT), true, false);
    private final FieldDefinition status = new FieldDefinition("candidate", "status", Sensitivity.INTERNAL,
            Ownership.WORKFLOW, MaskingProfile.NONE, List.of(Operation.READ, Operation.WRITE), false, false);
    private final FieldAuthorizationEvaluator evaluator = new FieldAuthorizationEvaluator(Map.of(email.identifier(), email, status.identifier(), status));

    @Test
    void canonicalDenialCannotExposeARestrictedField() {
        FieldAuthorizationDecision decision = evaluator.evaluate(request("email", Operation.READ, CanonicalSecurityContracts.DecisionOutcome.DENY, false));
        assertFalse(decision.permitted());
        assertEquals(Disclosure.OMIT, decision.disclosure());
        assertEquals("CANONICAL_PERMISSION_DENIED", decision.reasonCode());
        assertTrue(evaluator.project(Map.of("email", "ada@example.test"), "candidate", Map.of("email", decision)).isEmpty());
    }

    @Test
    void restrictedFieldIsMaskedUnlessRawRevelationWasSeparatelyApproved() {
        FieldAuthorizationDecision masked = evaluator.evaluate(request("email", Operation.READ, CanonicalSecurityContracts.DecisionOutcome.ALLOW, false));
        assertEquals(Disclosure.MASK, masked.disclosure());
        assertEquals("***a@example.test", evaluator.project(Map.of("email", "ada@example.test"), "candidate", Map.of("email", masked)).get("email"));
    }

    @Test
    void unknownAndOverPostedFieldsAreRejected() {
        FieldAuthorizationDecision allowed = evaluator.evaluate(request("status", Operation.WRITE, CanonicalSecurityContracts.DecisionOutcome.ALLOW, true));
        assertThrows(FieldAuthorizationViolation.class, () -> evaluator.assertMutable(Map.of("admin", true), "candidate", Map.of("status", allowed)));
    }

    @Test
    void nullDoesNotSilentlyClearAFieldWithoutClearAuthority() {
        FieldAuthorizationDecision allowed = evaluator.evaluate(request("status", Operation.WRITE, CanonicalSecurityContracts.DecisionOutcome.ALLOW, true));
        assertThrows(FieldAuthorizationViolation.class, () -> evaluator.assertMutable(java.util.Collections.singletonMap("status", null), "candidate", Map.of("status", allowed)));
    }

    private FieldAuthorizationRequest request(String field, Operation operation, CanonicalSecurityContracts.DecisionOutcome permission, boolean raw) {
        return new FieldAuthorizationRequest(7L, 1L, "candidate", "42", field, operation, true, permission, raw, "test-correlation");
    }
}
