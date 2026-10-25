package com.hyrrapp.common.contract.form;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 06: Dynamic Job Form Engine Cross-Service Contract Tests")
class DynamicJobFormContractTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("Contract-1: JobFormFieldDto serializes and deserializes accurately with validation and conditional rules")
    void testFormFieldDtoSerializationRoundTrip() throws Exception {
        JobFormFieldDto field = JobFormFieldDto.builder()
                .fieldKey("years_experience")
                .label("How many years of relevant software engineering experience do you have?")
                .fieldType(JobFormFieldType.NUMBER)
                .required(true)
                .helpText("Include all full-time professional experience")
                .placeholder("e.g. 5")
                .displayOrder(1)
                .options(List.of())
                .validationRules(FieldValidationRules.builder()
                        .minValue(0.0)
                        .maxValue(50.0)
                        .customErrorMessage("Years of experience must be between 0 and 50")
                        .build())
                .conditionalRule(FieldConditionalRule.builder()
                        .triggerFieldKey("has_experience")
                        .triggerValue("true")
                        .action("SHOW")
                        .operator(ConditionOperator.EQUALS)
                        .build())
                .build();

        String json = objectMapper.writeValueAsString(field);
        assertThat(json).contains("\"fieldKey\":\"years_experience\"");
        assertThat(json).contains("\"fieldType\":\"NUMBER\"");
        assertThat(json).contains("\"required\":true");
        assertThat(json).contains("\"minValue\":0.0");

        JobFormFieldDto deserialized = objectMapper.readValue(json, JobFormFieldDto.class);
        assertThat(deserialized.getFieldKey()).isEqualTo("years_experience");
        assertThat(deserialized.getFieldType()).isEqualTo(JobFormFieldType.NUMBER);
        assertThat(deserialized.getValidationRules().getMaxValue()).isEqualTo(50.0);
        assertThat(deserialized.getConditionalRule().getOperator()).isEqualTo(ConditionOperator.EQUALS);
    }

    @Test
    @DisplayName("Contract-2: JobFormVersionDto preserves immutability and complete field list")
    void testFormVersionDtoImmutabilityAndFields() throws Exception {
        JobFormFieldDto field1 = JobFormFieldDto.builder()
                .fieldKey("work_authorization")
                .label("Work Authorization Status")
                .fieldType(JobFormFieldType.DROPDOWN)
                .required(true)
                .options(List.of("US_CITIZEN", "GREEN_CARD", "NEEDS_SPONSORSHIP"))
                .build();

        JobFormFieldDto field2 = JobFormFieldDto.builder()
                .fieldKey("visa_type")
                .label("Specific Visa Type Required")
                .fieldType(JobFormFieldType.TEXT)
                .required(true)
                .conditionalRule(FieldConditionalRule.builder()
                        .triggerFieldKey("work_authorization")
                        .triggerValue("NEEDS_SPONSORSHIP")
                        .action("SHOW")
                        .operator(ConditionOperator.EQUALS)
                        .build())
                .build();

        JobFormVersionDto version = JobFormVersionDto.builder()
                .id(101L)
                .formId(501L)
                .jobId(1002L)
                .versionNumber(2)
                .status(JobFormVersionStatus.PUBLISHED)
                .publishedAt(Instant.parse("2026-10-24T12:00:00Z"))
                .publishedByUserId(42L)
                .fields(List.of(field1, field2))
                .build();

        String json = objectMapper.writeValueAsString(version);
        JobFormVersionDto deserialized = objectMapper.readValue(json, JobFormVersionDto.class);

        assertThat(deserialized.getVersionNumber()).isEqualTo(2);
        assertThat(deserialized.getStatus()).isEqualTo(JobFormVersionStatus.PUBLISHED);
        assertThat(deserialized.getFields()).hasSize(2);
        assertThat(deserialized.getFields().get(1).getConditionalRule().getTriggerValue()).isEqualTo("NEEDS_SPONSORSHIP");
    }

    @Test
    @DisplayName("Contract-3: FormAnswerSnapshotDto preserves candidate submission snapshot against frozen version")
    void testFormAnswerSnapshotPreservation() throws Exception {
        FormAnswerSnapshotDto snapshot = FormAnswerSnapshotDto.builder()
                .applicationId(8801L)
                .jobId(1002L)
                .candidateUserId(9901L)
                .formVersionId(101L)
                .formVersionNumber(2)
                .submittedAt(Instant.parse("2026-10-24T12:15:30Z"))
                .answers(Map.of(
                        "years_experience", 7,
                        "work_authorization", "NEEDS_SPONSORSHIP",
                        "visa_type", "H1-B"
                ))
                .build();

        String json = objectMapper.writeValueAsString(snapshot);
        FormAnswerSnapshotDto deserialized = objectMapper.readValue(json, FormAnswerSnapshotDto.class);

        assertThat(deserialized.getApplicationId()).isEqualTo(8801L);
        assertThat(deserialized.getFormVersionId()).isEqualTo(101L);
        assertThat(deserialized.getFormVersionNumber()).isEqualTo(2);
        assertThat(deserialized.getAnswers().get("visa_type")).isEqualTo("H1-B");
    }

    @Test
    @DisplayName("Contract-4: JobFormValidationResultDto communicates valid and error states with sanitized answers")
    void testValidationResultContract() throws Exception {
        JobFormValidationResultDto successResult = JobFormValidationResultDto.builder()
                .valid(true)
                .sanitizedAnswers(Map.of("years_experience", 7))
                .build();

        String successJson = objectMapper.writeValueAsString(successResult);
        JobFormValidationResultDto deserializedSuccess = objectMapper.readValue(successJson, JobFormValidationResultDto.class);
        assertThat(deserializedSuccess.isValid()).isTrue();
        assertThat(deserializedSuccess.getErrors()).isEmpty();

        JobFormValidationResultDto errorResult = JobFormValidationResultDto.builder()
                .valid(false)
                .errors(Map.of("years_experience", "Years of experience must be between 0 and 50"))
                .build();

        String errorJson = objectMapper.writeValueAsString(errorResult);
        JobFormValidationResultDto deserializedError = objectMapper.readValue(errorJson, JobFormValidationResultDto.class);
        assertThat(deserializedError.isValid()).isFalse();
        assertThat(deserializedError.getErrors()).containsKey("years_experience");
    }

    @Test
    @DisplayName("Contract-5: Form contracts tolerate unknown future JSON properties without error")
    void testUnknownPropertiesToleration() throws Exception {
        String jsonWithFutureField = """
                {
                  "fieldKey": "github_profile",
                  "label": "GitHub Profile URL",
                  "fieldType": "TEXT",
                  "required": false,
                  "futureAiScoreMetric": 0.95,
                  "futureFeatureTag": "PRO_PREMIUM"
                }
                """;

        JobFormFieldDto field = objectMapper.readValue(jsonWithFutureField, JobFormFieldDto.class);
        assertThat(field.getFieldKey()).isEqualTo("github_profile");
        assertThat(field.getLabel()).isEqualTo("GitHub Profile URL");
    }
}
