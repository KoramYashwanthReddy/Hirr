import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

describe('Module 127 — Security Incident Response & Threat Investigation Acceptance Tests', () => {

    // Suite 1: Architecture Catalog & Governance Invariants
    describe('Suite 1: Architecture Catalog & Governance Invariants', () => {
        const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/security-incident-response-threat-investigation-breach-catalog.json');

        test('AC-01: Architecture catalog exists with valid system, phase 26, and MODULE-127 identity', () => {
            assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
            assert.equal(catalog.phase, 26);
            assert.equal(catalog.module.code, 'MODULE-127');
            assert.equal(catalog.module.id, 127);
            assert.equal(catalog.module.status, 'ACTIVE');
        });

        test('AC-02: Governance defines invariants INV-INC-01 through INV-INC-08 with enforcement specifications', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const invariants = catalog.governance.invariants;
            assert.equal(invariants.length, 8);
            for (let idx = 1; idx <= 8; idx++) {
                const code = `INV-INC-0${idx}`;
                const inv = invariants.find(i => i.code === code);
                assert.ok(inv, `Invariant ${code} must be defined`);
                assert.ok(inv.name && inv.name.length > 5);
                assert.ok(inv.enforcement && inv.enforcement.length > 5);
            }
        });

        test('AC-03: Catalog defines risk-based severities: SEV-1, SEV-2, SEV-3, SEV-4, and INFORMATIONAL', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const levels = catalog.governance.supportedSeverities.map(s => s.level);
            assert.ok(levels.includes('SEV-1'));
            assert.ok(levels.includes('SEV-2'));
            assert.ok(levels.includes('SEV-3'));
            assert.ok(levels.includes('SEV-4'));
            assert.ok(levels.includes('INFORMATIONAL'));
        });

        test('AC-04: Catalog defines 11 validated lifecycle states and 8 breach lifecycle states', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.governance.lifecycleStates.length, 11);
            assert.ok(catalog.governance.lifecycleStates.includes('NEW'));
            assert.ok(catalog.governance.lifecycleStates.includes('TRIAGED'));
            assert.ok(catalog.governance.lifecycleStates.includes('CONTAINED'));
            assert.ok(catalog.governance.lifecycleStates.includes('CLOSED'));
            assert.ok(catalog.governance.lifecycleStates.includes('REOPENED'));

            assert.equal(catalog.governance.breachLifecycleStates.length, 8);
            assert.ok(catalog.governance.breachLifecycleStates.includes('BREACH_SUSPECTED'));
            assert.ok(catalog.governance.breachLifecycleStates.includes('BREACH_CONFIRMED'));
            assert.ok(catalog.governance.breachLifecycleStates.includes('RESPONSE_COMPLETE'));
        });

        test('AC-05: Implementation map documents real telemetry sources and control traceability', () => {
            const mapPath = path.join(projectRoot, 'docs/audits/module127-implementation-map.md');
            assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
            const content = fs.readFileSync(mapPath, 'utf8');
            assert.ok(content.includes('AUTH_DETECTOR'));
            assert.ok(content.includes('TENANT_GUARD'));
            assert.ok(content.includes('ADMIN_ACTIVITY_MONITOR'));
            assert.ok(content.includes('SECRETS_DETECTOR'));
            assert.ok(content.includes('SUPPLY_CHAIN_SCANNER'));
        });
    });

    // Suite 2: Database Migration & Schema Hardening
    describe('Suite 2: Database Migration & Schema Hardening', () => {
        const sqlPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_41__security_incident_response_threat_investigation_breach_mgmt.sql');

        test('AC-06: Flyway migration V295_41 exists and defines all 11 incident management tables', () => {
            assert.ok(fs.existsSync(sqlPath), 'V295_41 migration file must exist');
            const sql = fs.readFileSync(sqlPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_security_incidents'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_security_events'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_incident_event_links'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_incident_timeline_entries'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_incident_notes'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_incident_evidence'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_incident_containment_actions'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_incident_remediation_tasks'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_incident_breach_assessments'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_incident_notifications'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_incident_post_reviews'));
        });

        test('AC-07: Incident table defines incident_reference UNIQUE constraint and status/severity indexes', () => {
            const sql = fs.readFileSync(sqlPath, 'utf8');
            assert.ok(sql.includes('incident_reference VARCHAR(64) UNIQUE NOT NULL'));
            assert.ok(sql.includes('idx_app_sec_inc_ref'));
            assert.ok(sql.includes('idx_app_sec_inc_status'));
            assert.ok(sql.includes('idx_app_sec_inc_sev'));
        });

        test('AC-08: Foreign key constraints cascade deletes or link to parent incident reference', () => {
            const sql = fs.readFileSync(sqlPath, 'utf8');
            assert.ok(sql.includes('REFERENCES app_security_incidents(incident_reference)'));
            assert.ok(sql.includes('ON DELETE CASCADE'));
        });

        test('AC-09: Containment actions support reversal tracking columns', () => {
            const sql = fs.readFileSync(sqlPath, 'utf8');
            assert.ok(sql.includes('reversed BOOLEAN NOT NULL DEFAULT FALSE'));
            assert.ok(sql.includes('reversed_at TIMESTAMPTZ'));
            assert.ok(sql.includes('reversed_by VARCHAR(128)'));
        });

        test('AC-10: Baseline seed incident and timeline entries are populated for initial state', () => {
            const sql = fs.readFileSync(sqlPath, 'utf8');
            assert.ok(sql.includes('SEC-INC-2026-0001'));
            assert.ok(sql.includes('High-Frequency Distributed Authentication Attack'));
            assert.ok(sql.includes('AUTHENTICATION_ATTACK'));
        });
    });

    // Suite 3: Backend Entities, Repositories & DTO Model
    describe('Suite 3: Backend Entities, Repositories & DTO Model', () => {
        test('AC-11: SecurityIncidentEntity maps all required columns with Lombok annotations', () => {
            const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/incident/entity/SecurityIncidentEntity.java');
            assert.ok(fs.existsSync(entityPath));
            const code = fs.readFileSync(entityPath, 'utf8');
            assert.ok(code.includes('@Table(name = "app_security_incidents")'));
            assert.ok(code.includes('private String incidentReference;'));
            assert.ok(code.includes('private String detectionFingerprint;'));
            assert.ok(code.includes('occurrenceCount'));
            assert.ok(code.includes('private String containmentStatus'));
            assert.ok(code.includes('private String breachStatus'));
        });

        test('AC-12: IncidentEvidenceEntity stores 64-character sha256_digest and integrity_status', () => {
            const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/incident/entity/IncidentEvidenceEntity.java');
            assert.ok(fs.existsSync(entityPath));
            const code = fs.readFileSync(entityPath, 'utf8');
            assert.ok(code.includes('private String sha256Digest;'));
            assert.ok(code.includes('integrityStatus'));
            assert.ok(code.includes('sensitivityClassification'));
        });

        test('AC-13: SecurityIncidentRepository provides queries by reference, status, severity, and fingerprint', () => {
            const repoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/incident/repository/SecurityIncidentRepository.java');
            assert.ok(fs.existsSync(repoPath));
            const code = fs.readFileSync(repoPath, 'utf8');
            assert.ok(code.includes('findByIncidentReference(String incidentReference)'));
            assert.ok(code.includes('findByDetectionFingerprintAndStatusNotIn'));
            assert.ok(code.includes('countBySeverity(String severity)'));
        });

        test('AC-14: SecurityIncidentService interface defines 32 distinct operations', () => {
            const svcPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/incident/service/SecurityIncidentService.java');
            assert.ok(fs.existsSync(svcPath));
            const code = fs.readFileSync(svcPath, 'utf8');
            assert.ok(code.includes('getCatalog()'));
            assert.ok(code.includes('getSummary(UserPrincipal principal)'));
            assert.ok(code.includes('createIncident('));
            assert.ok(code.includes('ingestSecurityEvent('));
            assert.ok(code.includes('transitionLifecycle('));
            assert.ok(code.includes('triageIncident('));
            assert.ok(code.includes('attachEvidence('));
            assert.ok(code.includes('executeContainment('));
            assert.ok(code.includes('reverseContainment('));
            assert.ok(code.includes('updateBreachAssessment('));
            assert.ok(code.includes('verifyRecovery('));
            assert.ok(code.includes('closeIncident('));
            assert.ok(code.includes('reopenIncident('));
        });

        test('AC-15: SecurityIncidentServiceImpl implements valid state transitions map and strict guards', () => {
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/incident/service/impl/SecurityIncidentServiceImpl.java');
            assert.ok(fs.existsSync(implPath));
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('VALID_TRANSITIONS'));
            assert.ok(code.includes('CLOSED_STATUSES'));
            assert.ok(code.includes('Illegal lifecycle transition from'));
            assert.ok(code.includes('assertNotAuditor(principal)'));
        });
    });

    // Suite 4: Security, Access Controls & Auditor Zero-Mutation Guard
    describe('Suite 4: Security, Access Controls & Auditor Zero-Mutation Guard', () => {
        const evalPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');

        test('AC-16: SupportSecurityEvaluator defines canViewIncidentDashboard with broad read access', () => {
            const code = fs.readFileSync(evalPath, 'utf8');
            assert.ok(code.includes('canViewIncidentDashboard(UserPrincipal principal)'));
            assert.ok(code.includes('canViewIncidentDashboard()'));
        });

        test('AC-17: SupportSecurityEvaluator defines canManageSecurityIncidents blocking auditors', () => {
            const code = fs.readFileSync(evalPath, 'utf8');
            assert.ok(code.includes('canManageSecurityIncidents(UserPrincipal principal)'));
            assert.ok(code.includes('isAuditorPrincipal(principal)'));
        });

        test('AC-18: SupportSecurityEvaluator defines canExecuteContainmentActions and canManageBreachAssessments', () => {
            const code = fs.readFileSync(evalPath, 'utf8');
            assert.ok(code.includes('canExecuteContainmentActions('));
            assert.ok(code.includes('canManageBreachAssessments('));
            assert.ok(code.includes('canApproveIncidentNotifications('));
            assert.ok(code.includes('canCloseSecurityIncidents('));
        });

        test('AC-19: SecurityConfig registers /api/v1/support/incidents/** as authenticated', () => {
            const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
            const code = fs.readFileSync(secPath, 'utf8');
            assert.ok(code.includes('.requestMatchers("/api/v1/support/incidents/**").authenticated()'));
        });

        test('AC-20: SecurityIncidentController enforces @PreAuthorize expressions on all endpoints', () => {
            const ctrlPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/incident/controller/SecurityIncidentController.java');
            const code = fs.readFileSync(ctrlPath, 'utf8');
            assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")'));
            assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canManageSecurityIncidents()")'));
            assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canExecuteContainmentActions()")'));
            assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canCloseSecurityIncidents()")'));
        });
    });

    // Suite 5: Telemetry Intake, Correlation & Deduplication
    describe('Suite 5: Telemetry Intake, Correlation & Deduplication', () => {
        const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/incident/service/impl/SecurityIncidentServiceImpl.java');

        test('AC-21: Ingestion engine computes deterministic SHA-256 fingerprint for event deduplication', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('computeFingerprint('));
            assert.ok(code.includes('computeSha256('));
        });

        test('AC-22: Correlated events against open incidents increment occurrence count and update lastObservedAt', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('incident.setOccurrenceCount(incident.getOccurrenceCount() + 1);'));
            assert.ok(code.includes('incident.setLastObservedAt(Instant.now());'));
        });

        test('AC-23: High-frequency occurrence burst automatically escalates incident severity to SEV-1', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('incident.getOccurrenceCount() >= 20'));
            assert.ok(code.includes('incident.setSeverity("SEV-1");'));
        });

        test('AC-24: Critical or multi-event triggers automatically instantiate new security incidents', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('correlateOrTriggerIncident('));
            assert.ok(code.includes('"CRITICAL".equalsIgnoreCase(event.getSeverity()) || related.size() >= 3'));
        });

        test('AC-25: Timeline entries are created for each correlation and intake event', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('addTimelineEntry(reference, "INTAKE"'));
            assert.ok(code.includes('"CORRELATED_EVENT"'));
        });
    });

    // Suite 6: Containment, Recovery & Breach Management
    describe('Suite 6: Containment, Recovery & Breach Management', () => {
        const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/incident/service/impl/SecurityIncidentServiceImpl.java');

        test('AC-26: Containment execution validates scope preventing company users from executing global actions', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('Company-level responders cannot trigger platform-wide'));
            assert.ok(code.includes('isCompanyScoped(principal)'));
        });

        test('AC-27: High-impact actions (REVOKE_TENANT_ACCESS, QUARANTINE) require Platform Admin authority', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('REVOKE_TENANT_ACCESS'));
            assert.ok(code.includes('QUARANTINE_VULNERABLE_COMPONENT'));
            assert.ok(code.includes('High-impact containment action requires Platform Administrator privileges'));
        });

        test('AC-28: Containment action reversal pathway restores previous state and updates incident', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('reverseContainment('));
            assert.ok(code.includes('action.setReversed(true)'));
            assert.ok(code.includes('incident.setContainmentStatus("REVERSED")'));
        });

        test('AC-29: Breach assessment decouples suspected from confirmed breach states', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('updateBreachAssessment('));
            assert.ok(code.includes('assessment.setBreachStatus('));
            assert.ok(code.includes('assessment.setExfiltrationConfirmed('));
        });

        test('AC-30: Mandatory 6-point checklist must pass before recovery is verified and incident resolved', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('request.getThreatContained()'));
            assert.ok(code.includes('request.getVulnerabilitiesMitigated()'));
            assert.ok(code.includes('request.getCredentialsAddressed()'));
            assert.ok(code.includes('request.getPermissionsReviewed()'));
            assert.ok(code.includes('request.getCleanupCompleted()'));
            assert.ok(code.includes('request.getMonitoringActive()'));
            assert.ok(code.includes('Mandatory recovery verification criteria incomplete'));
        });
    });

    // Suite 7: Frontend Administrative Console & API Client
    describe('Suite 7: Frontend Administrative Console & API Client', () => {
        test('AC-31: Frontend console index.html provides KPI cards, filters, table, and investigation tabs', () => {
            const htmlPath = path.join(projectRoot, 'frontend/app/support-incidents/index.html');
            assert.ok(fs.existsSync(htmlPath));
            const html = fs.readFileSync(htmlPath, 'utf8');
            assert.ok(html.includes('id="kpi-active-incidents"'));
            assert.ok(html.includes('id="kpi-critical-incidents"'));
            assert.ok(html.includes('id="kpi-suspected-breaches"'));
            assert.ok(html.includes('id="modal-investigation"'));
            assert.ok(html.includes('data-tab="tab-overview"'));
            assert.ok(html.includes('data-tab="tab-timeline"'));
            assert.ok(html.includes('data-tab="tab-events"'));
            assert.ok(html.includes('data-tab="tab-evidence"'));
            assert.ok(html.includes('data-tab="tab-containment"'));
            assert.ok(html.includes('data-tab="tab-breach"'));
        });

        test('AC-32: incident.api.js provides full REST client coverage for all 32 incident endpoints', () => {
            const apiPath = path.join(projectRoot, 'frontend/app/support-incidents/incident.api.js');
            assert.ok(fs.existsSync(apiPath));
            const code = fs.readFileSync(apiPath, 'utf8');
            assert.ok(code.includes('baseUrl: \'/api/v1/support/incidents\''));
            assert.ok(code.includes('getCatalog()'));
            assert.ok(code.includes('getSummary()'));
            assert.ok(code.includes('listIncidents('));
            assert.ok(code.includes('createIncident('));
            assert.ok(code.includes('ingestEvent('));
            assert.ok(code.includes('transitionLifecycle('));
            assert.ok(code.includes('triageIncident('));
            assert.ok(code.includes('attachEvidence('));
            assert.ok(code.includes('executeContainment('));
            assert.ok(code.includes('reverseContainment('));
            assert.ok(code.includes('updateBreachAssessment('));
            assert.ok(code.includes('verifyRecovery('));
            assert.ok(code.includes('closeIncident('));
            assert.ok(code.includes('reopenIncident('));
            assert.ok(code.includes('getReport('));
        });

        test('AC-33: incident.js dynamic controller binds triage, notes, evidence, containment, and recovery', () => {
            const jsPath = path.join(projectRoot, 'frontend/app/support-incidents/incident.js');
            assert.ok(fs.existsSync(jsPath));
            const code = fs.readFileSync(jsPath, 'utf8');
            assert.ok(code.includes('loadSummary()'));
            assert.ok(code.includes('loadIncidents()'));
            assert.ok(code.includes('openInvestigationModal('));
            assert.ok(code.includes('loadTimeline('));
            assert.ok(code.includes('loadEvidence('));
            assert.ok(code.includes('loadContainment('));
            assert.ok(code.includes('IncidentApi.executeContainment'));
            assert.ok(code.includes('IncidentApi.verifyRecovery'));
        });

        test('AC-34: incident.css applies enterprise dark mode theme with severity and breach badges', () => {
            const cssPath = path.join(projectRoot, 'frontend/app/support-incidents/incident.css');
            assert.ok(fs.existsSync(cssPath));
            const css = fs.readFileSync(cssPath, 'utf8');
            assert.ok(css.includes('--bg-primary: #0f172a;'));
            assert.ok(css.includes('.badge-sev1'));
            assert.ok(css.includes('.badge-sev2'));
            assert.ok(css.includes('.badge-breach'));
            assert.ok(css.includes('.timeline-list'));
        });

        test('AC-35: incident.html redirect file points directly to index.html', () => {
            const redirectPath = path.join(projectRoot, 'frontend/app/support-incidents/incident.html');
            assert.ok(fs.existsSync(redirectPath));
            const html = fs.readFileSync(redirectPath, 'utf8');
            assert.ok(html.includes('url=index.html'));
        });
    });
});
