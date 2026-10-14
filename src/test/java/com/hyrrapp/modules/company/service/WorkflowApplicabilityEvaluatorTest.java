package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorkflowApplicabilityEvaluatorTest {

    private final WorkflowApplicabilityEvaluator evaluator = new WorkflowApplicabilityEvaluator();

    @Test
    void allRuleDoesNotRequireCompanyContext() {
        assertTrue(evaluator.evaluate("ALL", null, null, null).applicable());
    }

    @Test
    void indiaEntityRuleUsesJurisdiction() {
        assertTrue(evaluator.evaluate("INDIA_ENTITY", "India", null, null).applicable());
        assertFalse(evaluator.evaluate("INDIA_ENTITY", "Canada", null, null).applicable());
        assertThrows(BadRequestException.class, () -> evaluator.evaluate("INDIA_ENTITY", null, null, null));
    }

    @Test
    void gstRuleRequiresExplicitRegistrationAndIndiaJurisdiction() {
        assertFalse(evaluator.evaluate("GST_REGISTERED", "India", null, null).applicable());
        assertFalse(evaluator.evaluate("GST_REGISTERED", "India", null, "NON_GST").applicable());
        assertTrue(evaluator.evaluate("GST_REGISTERED", "India", "29AAAAA0000A1Z5", null).applicable());
        assertTrue(evaluator.evaluate("GST_REGISTERED", "India", null, "GST_REGISTERED").applicable());
        assertFalse(evaluator.evaluate("GST_REGISTERED", "United States", "29AAAAA0000A1Z5", null).applicable());
    }

    @Test
    void unsupportedApplicabilityRulesFailClosed() {
        assertThrows(BadRequestException.class, () -> evaluator.evaluate("UNKNOWN_RULE", "India", null, null));
        assertThrows(BadRequestException.class, () -> evaluator.evaluate("GST_REGISTERED", "India", null, "MAYBE"));
    }
}
