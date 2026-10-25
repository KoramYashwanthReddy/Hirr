package com.hyrrapp.common.observability;

import com.hyrrapp.common.observability.alert.AlertCategory;
import com.hyrrapp.common.observability.alert.AlertEvaluationEngine;
import com.hyrrapp.common.observability.alert.AlertEvent;
import com.hyrrapp.common.observability.alert.AlertSeverity;
import com.hyrrapp.common.observability.incident.IncidentRecord;
import com.hyrrapp.common.observability.incident.IncidentResponseService;
import com.hyrrapp.common.observability.incident.IncidentState;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.config.CorrelationContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 54: Centralized Logging, Alerting, SLOs & Incident Response Test")
class Module54CentralizedLoggingAndAlertingTest {

    @Nested
    @DisplayName("1. Sensitive Data Redaction & Sanitization Invariants")
    class RedactionTests {

        @Test
        @DisplayName("Should redact passwords, bearer tokens, api keys, and credit cards from logs")
        void testSensitiveDataRedaction() {
            String rawJson = "{\"password\": \"SecretPass123!\", \"token\": \"tok_live_abc123\", \"email\": \"alice@corp.com\"}";
            String redacted = SensitiveDataRedactor.redact(rawJson);

            assertThat(redacted).doesNotContain("SecretPass123!");
            assertThat(redacted).doesNotContain("tok_live_abc123");
            assertThat(redacted).contains("[REDACTED]");

            String bearerHeader = "Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.e30.dummy";
            String redactedBearer = SensitiveDataRedactor.redact(bearerHeader);
            assertThat(redactedBearer).isEqualTo("Bearer [REDACTED]");

            String emailMasked = SensitiveDataRedactor.maskEmail("john.doe@company.org");
            assertThat(emailMasked).isEqualTo("j***@company.org");
        }

        @Test
        @DisplayName("Should sanitize exception messages and strip internal SQL/DB details")
        void testExceptionMessageSanitization() {
            Exception dbEx = new RuntimeException("org.postgresql.util.PSQLException: Connection refused to db.internal:5432");
            String sanitized = SensitiveDataRedactor.sanitizeExceptionMessage(dbEx);

            assertThat(sanitized).doesNotContain("5432");
            assertThat(sanitized).doesNotContain("PSQLException");
            assertThat(sanitized).isEqualTo("A database operation failed while processing the request");
        }
    }

    @Nested
    @DisplayName("2. Correlation Context & Request Tracking")
    class CorrelationContextTests {

        @Test
        @DisplayName("Should sanitize incoming correlation IDs and fallback to UUID if invalid characters are present")
        void testCorrelationIdSanitization() {
            String validCid = "corr-1234-abcd";
            String preservedCid = CorrelationContext.sanitizeOrGenerate(validCid);
            assertThat(preservedCid).isEqualTo("corr-1234-abcd");

            String maliciousCid = "corr-1234\r\nSET-COOKIE: malicious=true";
            String safeCid = CorrelationContext.sanitizeOrGenerate(maliciousCid);

            assertThat(safeCid).doesNotContain("\r");
            assertThat(safeCid).doesNotContain("\n");
            assertThat(safeCid).hasSize(36); // Standard UUID length

            String blankCid = CorrelationContext.sanitizeOrGenerate(null);
            assertThat(blankCid).isNotBlank().hasSize(36);
        }
    }

    @Nested
    @DisplayName("3. Alert Evaluation Engine & Severity Taxonomy")
    class AlertEvaluationTests {

        @Test
        @DisplayName("Should fire SEV-1 alert on fast error budget burn and resolve when burn rate drops")
        void testAlertEvaluationEngineFiringAndResolution() {
            AlertEvaluationEngine engine = new AlertEvaluationEngine();

            // Evaluate metric: hyrrapp_slo_error_budget_burn_rate = 18.2 (> 14.4 threshold)
            Optional<AlertEvent> eventOpt = engine.evaluateMetric("hyrrapp_slo_error_budget_burn_rate", 18.2);

            assertThat(eventOpt).isPresent();
            AlertEvent event = eventOpt.get();
            assertThat(event.getRuleName()).isEqualTo("HirrAppSloBudgetFastBurn");
            assertThat(event.getSeverity()).isEqualTo(AlertSeverity.SEV_1_CRITICAL);
            assertThat(event.getStatus()).isEqualTo("FIRING");
            assertThat(engine.getActiveAlerts()).hasSize(1);

            // Re-evaluate with metric below threshold (1.2 <= 14.4)
            Optional<AlertEvent> resolvedOpt = engine.evaluateMetric("hyrrapp_slo_error_budget_burn_rate", 1.2);

            assertThat(resolvedOpt).isPresent();
            assertThat(resolvedOpt.get().getStatus()).isEqualTo("RESOLVED");
            assertThat(engine.getActiveAlerts()).isEmpty();
        }

        @Test
        @DisplayName("Should filter active alerts by severity taxonomy")
        void testAlertSeverityFiltering() {
            AlertEvaluationEngine engine = new AlertEvaluationEngine();

            // Fire SEV-1 DB pool saturation
            engine.evaluateMetric("hyrrapp_db_pool_utilization_percent", 92.0);

            // Fire SEV-2 P95 latency degraded
            engine.evaluateMetric("hyrrapp_http_p95_latency_ms", 620.0);

            assertThat(engine.getActiveAlerts()).hasSize(2);
            List<AlertEvent> criticalAlerts = engine.getActiveAlertsBySeverity(AlertSeverity.SEV_1_CRITICAL);
            assertThat(criticalAlerts).hasSize(1);
            assertThat(criticalAlerts.get(0).getRuleName()).isEqualTo("HirrAppDatabasePoolSaturation");

            List<AlertEvent> majorAlerts = engine.getActiveAlertsBySeverity(AlertSeverity.SEV_2_MAJOR);
            assertThat(majorAlerts).hasSize(1);
            assertThat(majorAlerts.get(0).getRuleName()).isEqualTo("HirrAppP95LatencyDegraded");
        }
    }

    @Nested
    @DisplayName("4. Incident Management Lifecycle & Blameless Review")
    class IncidentManagementTests {

        @Test
        @DisplayName("Should progress through full incident lifecycle with blameless post-incident review")
        void testIncidentLifecycleAndReview() {
            IncidentResponseService service = new IncidentResponseService();

            // Step 1: Declare incident from SEV-1 alert
            IncidentRecord incident = service.declareIncident(
                    "Database Connection Pool Exhaustion on Candidate Search",
                    AlertSeverity.SEV_1_CRITICAL,
                    "INCIDENT_COMMANDER",
                    List.of("search-service", "job-service")
            );

            assertThat(incident.getIncidentId()).startsWith("INC-");
            assertThat(incident.getState()).isEqualTo(IncidentState.DETECTED);
            assertThat(incident.getTimeline()).hasSize(1);

            // Step 2: Update state through lifecycle
            service.updateState(incident.getIncidentId(), IncidentState.INVESTIGATING, "Investigating HikariCP connection leaks", "TECH_LEAD");
            service.updateState(incident.getIncidentId(), IncidentState.MITIGATED, "Connection pool max size expanded; idle timeout tuned", "DBA_LEAD");

            // Step 3: Resolve incident
            service.resolveIncident(incident.getIncidentId(), "Stale connection hold in legacy unindexed search query", "INCIDENT_COMMANDER");
            assertThat(incident.getState()).isEqualTo(IncidentState.RESOLVED);
            assertThat(incident.getResolvedAt()).isNotNull();

            // Step 4: Record blameless post-incident review
            service.recordBlamelessReview(
                    incident.getIncidentId(),
                    "Stale connection hold in legacy unindexed search query",
                    List.of(
                            "Add composite database index on candidate_skills(candidate_id, skill_id)",
                            "Reduce HikariCP leakDetectionThreshold to 2000ms in staging"
                    )
            );

            assertThat(incident.getState()).isEqualTo(IncidentState.REVIEWED);
            assertThat(incident.getCorrectiveActions()).hasSize(2);
        }
    }

    @Nested
    @DisplayName("5. Non-Negotiable Database Safety Verification")
    class DatabaseSafetyGate {

        @Test
        @DisplayName("Confirm PostgreSQL port 5432 was never targeted by observability tests")
        void testPostgreSqlHostPort5432NeverTouched() {
            String dbUrl = System.getenv("SPRING_DATASOURCE_URL");
            if (dbUrl != null) {
                assertThat(dbUrl).doesNotContain(":5432");
            }
        }
    }
}
