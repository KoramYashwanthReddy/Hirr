package com.hyrrapp.modules.integration.versioning;

import com.hyrrapp.modules.integration.versioning.dto.FieldDifferenceDto;
import com.hyrrapp.modules.integration.versioning.model.ChangeClassification;
import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import com.hyrrapp.modules.integration.versioning.model.DiffChangeType;
import com.hyrrapp.modules.integration.versioning.service.IntegrationRiskAssessmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

class IntegrationRiskAssessmentServiceTest {

    private IntegrationRiskAssessmentService service;

    @BeforeEach
    void setUp() {
        service = new IntegrationRiskAssessmentService();
    }

    @Test
    @DisplayName("assessRisk: Credential reference modification classified as SECURITY_SENSITIVE and HIGH risk")
    void assessRisk_credentialReferenceChanged() {
        var result = service.assessRisk(
                "vault:github:v1",
                "vault:github:v2",
                Map.of(),
                Map.of(),
                Collections.emptyList(),
                false
        );

        assertThat(result.classification()).isEqualTo(ChangeClassification.SECURITY_SENSITIVE);
        assertThat(result.riskLevel()).isEqualTo(ChangeRiskLevel.HIGH);
        assertThat(result.requiresApproval()).isTrue();
        assertThat(result.reasons()).anyMatch(r -> r.contains("Vault credential reference changed"));
    }

    @Test
    @DisplayName("assessRisk: Downgrading HTTPS to HTTP URL triggers CRITICAL risk and BREAKING classification")
    void assessRisk_insecureHttpDowngrade() {
        FieldDifferenceDto diff = FieldDifferenceDto.builder()
                .fieldPath("api_url")
                .changeType(DiffChangeType.MODIFIED)
                .oldValue("https://api.github.com")
                .newValue("http://api.github.com")
                .build();

        var result = service.assessRisk(
                "vault:gh",
                "vault:gh",
                Map.of("api_url", "https://api.github.com"),
                Map.of("api_url", "http://api.github.com"),
                List.of(diff),
                false
        );

        assertThat(result.classification()).isEqualTo(ChangeClassification.BREAKING);
        assertThat(result.riskLevel()).isEqualTo(ChangeRiskLevel.CRITICAL);
        assertThat(result.requiresApproval()).isTrue();
        assertThat(result.reasons()).anyMatch(r -> r.contains("Insecure protocol downgrade"));
    }

    @Test
    @DisplayName("assessRisk: Field removal is classified as BREAKING and HIGH risk")
    void assessRisk_fieldRemoval() {
        FieldDifferenceDto diff = FieldDifferenceDto.builder()
                .fieldPath("org_name")
                .changeType(DiffChangeType.REMOVED)
                .oldValue("acme-corp")
                .newValue(null)
                .build();

        var result = service.assessRisk(
                "vault:gh",
                "vault:gh",
                Map.of("org_name", "acme-corp"),
                Map.of(),
                List.of(diff),
                false
        );

        assertThat(result.classification()).isEqualTo(ChangeClassification.BREAKING);
        assertThat(result.riskLevel()).isEqualTo(ChangeRiskLevel.HIGH);
        assertThat(result.reasons()).anyMatch(r -> r.contains("Configuration attribute removed"));
    }

    @Test
    @DisplayName("assessRisk: Adding optional non-breaking parameters classified as CONFIGURATION_CHANGE and LOW risk")
    void assessRisk_newOptionalFieldAdded() {
        FieldDifferenceDto diff = FieldDifferenceDto.builder()
                .fieldPath("poll_interval_seconds")
                .changeType(DiffChangeType.ADDED)
                .oldValue(null)
                .newValue(60)
                .build();

        var result = service.assessRisk(
                "vault:gh",
                "vault:gh",
                Map.of(),
                Map.of("poll_interval_seconds", 60),
                List.of(diff),
                false
        );

        assertThat(result.classification()).isEqualTo(ChangeClassification.CONFIGURATION_CHANGE);
        assertThat(result.riskLevel()).isEqualTo(ChangeRiskLevel.LOW);
        assertThat(result.requiresApproval()).isFalse();
    }

    @Test
    @DisplayName("assessRisk: Modifying only comments/descriptions classified as DOCUMENTATION_ONLY and LOW risk")
    void assessRisk_documentationOnly() {
        FieldDifferenceDto diff = FieldDifferenceDto.builder()
                .fieldPath("description")
                .changeType(DiffChangeType.MODIFIED)
                .oldValue("Old integration description")
                .newValue("Updated integration description")
                .build();

        var result = service.assessRisk(
                "vault:gh",
                "vault:gh",
                Map.of("description", "Old integration description"),
                Map.of("description", "Updated integration description"),
                List.of(diff),
                false
        );

        assertThat(result.classification()).isEqualTo(ChangeClassification.DOCUMENTATION_ONLY);
        assertThat(result.riskLevel()).isEqualTo(ChangeRiskLevel.LOW);
        assertThat(result.requiresApproval()).isFalse();
    }

    @Test
    @DisplayName("assessRisk: Production environment requires approval even for LOW risk changes")
    void assessRisk_productionEnvironmentEnforcesApproval() {
        FieldDifferenceDto diff = FieldDifferenceDto.builder()
                .fieldPath("notes")
                .changeType(DiffChangeType.MODIFIED)
                .oldValue("Dev note")
                .newValue("Prod note")
                .build();

        var result = service.assessRisk(
                "vault:gh",
                "vault:gh",
                Map.of("notes", "Dev note"),
                Map.of("notes", "Prod note"),
                List.of(diff),
                true // isProduction = true
        );

        assertThat(result.requiresApproval()).isTrue();
    }
}
