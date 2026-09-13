package com.hyrrapp.modules.automation.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConditionEvaluatorTest {

    private ConditionEvaluator evaluator;

    @BeforeEach
    void setUp() {
        evaluator = new ConditionEvaluator(new ObjectMapper());
    }

    @Test
    @DisplayName("Should return true for null or empty conditions")
    void testEmptyConditions() {
        assertThat(evaluator.evaluate(null, Map.of("status", "INTERVIEW"))).isTrue();
        assertThat(evaluator.evaluate("", Map.of("status", "INTERVIEW"))).isTrue();
        assertThat(evaluator.evaluate("[]", Map.of("status", "INTERVIEW"))).isTrue();
        assertThat(evaluator.evaluate("{}", Map.of("status", "INTERVIEW"))).isTrue();
    }

    @Test
    @DisplayName("Should evaluate EQUALS and NOT_EQUALS accurately")
    void testEqualsAndNotEquals() {
        String conditionEquals = "[{\"field\":\"status\",\"operator\":\"EQUALS\",\"value\":\"INTERVIEW\"}]";
        assertThat(evaluator.evaluate(conditionEquals, Map.of("status", "INTERVIEW"))).isTrue();
        assertThat(evaluator.evaluate(conditionEquals, Map.of("status", "OFFER"))).isFalse();

        String conditionNotEquals = "[{\"field\":\"status\",\"operator\":\"NOT_EQUALS\",\"value\":\"REJECTED\"}]";
        assertThat(evaluator.evaluate(conditionNotEquals, Map.of("status", "OFFER"))).isTrue();
        assertThat(evaluator.evaluate(conditionNotEquals, Map.of("status", "REJECTED"))).isFalse();
    }

    @Test
    @DisplayName("Should evaluate IN and CONTAINS accurately")
    void testInAndContains() {
        String conditionIn = "[{\"field\":\"round\",\"operator\":\"IN\",\"value\":\"TECHNICAL,MANAGERIAL\"}]";
        assertThat(evaluator.evaluate(conditionIn, Map.of("round", "TECHNICAL"))).isTrue();
        assertThat(evaluator.evaluate(conditionIn, Map.of("round", "HR"))).isFalse();

        String conditionContains = "[{\"field\":\"company\",\"operator\":\"CONTAINS\",\"value\":\"Google\"}]";
        assertThat(evaluator.evaluate(conditionContains, Map.of("company", "Google LLC"))).isTrue();
        assertThat(evaluator.evaluate(conditionContains, Map.of("company", "Meta"))).isFalse();
    }

    @Test
    @DisplayName("Should reject non-whitelisted fields and invalid operators")
    void testSecurityRejections() {
        String maliciousField = "[{\"field\":\"password\",\"operator\":\"EQUALS\",\"value\":\"secret\"}]";
        assertThat(evaluator.evaluate(maliciousField, Map.of("password", "secret"))).isFalse();

        String maliciousOperator = "[{\"field\":\"status\",\"operator\":\"EXEC_SQL\",\"value\":\"DROP TABLE\"}]";
        assertThat(evaluator.evaluate(maliciousOperator, Map.of("status", "INTERVIEW"))).isFalse();
    }
}
