// frontend/tests/module103-support-audit.test.mjs
// Acceptance test suite for HirrApp Module 103 — Support Audit Service, Sensitive Access Monitoring & Evidence Integrity

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified domains & invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/support-audit-sensitive-access-evidence-integrity-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Audit Catalog must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, '103');
    assert.equal(content.summary.moduleCode, 'MOD-103');
    assert.ok(content.phase.includes('Phase 21'));
    assert.ok(content.summary.domains.includes('CENTRALIZED_AUDIT_LOGGING'));
    assert.ok(content.summary.domains.includes('SENSITIVE_ACCESS_MONITORING'));
    assert.ok(content.summary.domains.includes('SUSPICIOUS_ACTIVITY_DETECTION'));
    assert.ok(content.summary.domains.includes('EVIDENCE_TAMPER_INTEGRITY'));

    // Check event categories
    assert.ok(content.summary.supportedEventCategories.includes('SENSITIVE_ACCESS'));
    assert.ok(content.summary.supportedEventCategories.includes('AUTHORIZATION'));
    assert.ok(content.summary.supportedEventCategories.includes('DATA_EXPORT'));
    assert.ok(content.summary.supportedEventCategories.includes('INTEGRITY_VERIFICATION'));

    // Check outcomes & alert lifecycle
    assert.ok(content.summary.supportedEventOutcomes.includes('SUCCESS'));
    assert.ok(content.summary.supportedEventOutcomes.includes('DENIED'));
    assert.ok(content.summary.alertLifecycleStates.includes('OPEN'));
    assert.ok(content.summary.alertLifecycleStates.includes('INVESTIGATING'));
    assert.ok(content.summary.alertLifecycleStates.includes('RESOLVED'));

    // Check invariants
    assert.ok(content.invariants.some(i => i.includes('Authoritative Server-Side Context')));
    assert.ok(content.invariants.some(i => i.includes('Cryptographic Hash Chaining')));
    assert.ok(content.invariants.some(i => i.includes('Auditor Zero-Mutation Guard')));
    assert.ok(content.invariants.some(i => i.includes('Tenant Boundary Scoping')));
    assert.ok(content.invariants.some(i => i.includes('Audit-the-Audit System')));
    assert.ok(content.invariants.some(i => i.includes('Data Minimization & Privacy Protection')));

    // Check default rules
    assert.ok(content.defaultDetectionRules.some(r => r.ruleId === 'RULE-DENIED-SPIKE'));
    assert.ok(content.defaultDetectionRules.some(r => r.ruleId === 'RULE-BULK-EXPORT'));
    assert.ok(content.defaultDetectionRules.some(r => r.ruleId === 'RULE-CROSS-TENANT'));
    assert.ok(content.defaultDetectionRules.some(r => r.ruleId === 'RULE-INTEGRITY-TAMPER'));

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module103-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_17'), 'Must reference migration V295_17');
    assert.ok(mapContent.includes('/api/v1/support/audit-platform/events'), 'Must document events endpoint');
    assert.ok(mapContent.includes('/api/v1/support/audit-platform/sensitive-access/summary'), 'Must document summary endpoint');
    assert.ok(mapContent.includes('/api/v1/support/audit-platform/alerts'), 'Must document alerts endpoint');
    assert.ok(mapContent.includes('/api/v1/support/audit-platform/integrity/verify'), 'Must document integrity verify endpoint');
});

test('AC-06 to AC-10: Database Migration V295_17 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_17__support_audit_sensitive_access_evidence_integrity.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_17 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_audit_platform_events'), 'Must create audit platform events table');
    assert.ok(sql.includes('support_audit_suspicious_alerts'), 'Must create suspicious alerts table');
    assert.ok(sql.includes('support_audit_integrity_runs'), 'Must create integrity runs table');
    assert.ok(sql.includes('support_audit_detection_rules'), 'Must create detection rules table');
    assert.ok(sql.includes('idx_sape_event_id'), 'Must create event_id index');
    assert.ok(sql.includes('idx_sape_chain'), 'Must create chain sequence index');
    assert.ok(sql.includes('idx_sasa_alert_id'), 'Must create alert_id index');
    assert.ok(sql.includes('idx_sair_run_id'), 'Must create run_id index');
    assert.ok(sql.includes('RULE-DENIED-SPIKE'), 'Must seed RULE-DENIED-SPIKE');
    assert.ok(sql.includes('RULE-INTEGRITY-TAMPER'), 'Must seed RULE-INTEGRITY-TAMPER');

    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/audit/platform/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportAuditPlatformEventEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportAuditSuspiciousAlertEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportAuditIntegrityRunEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportAuditDetectionRuleEntity.java')));

    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/audit/platform/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportAuditPlatformEventRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportAuditSuspiciousAlertRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportAuditIntegrityRunRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportAuditDetectionRuleRepository.java')));
});

test('AC-11 to AC-15: DTOs & Service Contract Specification', () => {
    const dtoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/audit/platform/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SupportAuditEventDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RecordAuditEventRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SearchAuditEventsRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AuditEventPageResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SensitiveAccessSummaryDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SuspiciousAlertDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'UpdateAlertStatusRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AuditIntegrityRunDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TriggerIntegrityVerificationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AuditDetectionRuleDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'UpdateDetectionRuleRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AuditPlatformCatalogDto.java')));

    const servicePath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/audit/platform/service/SupportAuditPlatformService.java');
    assert.ok(fs.existsSync(servicePath));
    const serviceContent = fs.readFileSync(servicePath, 'utf8');
    assert.ok(serviceContent.includes('recordEvent'));
    assert.ok(serviceContent.includes('stampIntegrity'));
    assert.ok(serviceContent.includes('computeRecordHash'));
    assert.ok(serviceContent.includes('searchAuditEvents'));
    assert.ok(serviceContent.includes('getSensitiveAccessSummary'));
    assert.ok(serviceContent.includes('listSuspiciousAlerts'));
    assert.ok(serviceContent.includes('updateAlertStatus'));
    assert.ok(serviceContent.includes('runIntegrityVerification'));
    assert.ok(serviceContent.includes('updateDetectionRule'));
});

test('AC-16 to AC-20: Cryptographic Hash Chaining & Integrity Invariants', () => {
    const implPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/audit/platform/service/impl/SupportAuditPlatformServiceImpl.java');
    assert.ok(fs.existsSync(implPath));
    const implContent = fs.readFileSync(implPath, 'utf8');

    // Hash chaining logic
    assert.ok(implContent.includes('GENESIS_HASH'));
    assert.ok(implContent.includes('computeRecordHash'));
    assert.ok(implContent.includes('MessageDigest.getInstance("SHA-256")'));

    // Tamper detection & verification
    assert.ok(implContent.includes('TAMPER_DETECTED'));
    assert.ok(implContent.includes('Broken hash chain linkage'));

    // Data minimization / redaction
    assert.ok(implContent.includes('sanitizeJsonMap'));
    assert.ok(implContent.includes('[REDACTED]'));

    // Auditor zero-mutation guard
    assert.ok(implContent.includes('assertNotAuditor'));

    // Immutable entity protection
    const entityPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/audit/platform/entity/SupportAuditPlatformEventEntity.java');
    const entityContent = fs.readFileSync(entityPath, 'utf8');
    assert.ok(entityContent.includes('onPreUpdate'));
    assert.ok(entityContent.includes('onPreRemove'));
    assert.ok(entityContent.includes('strictly immutable'));
});

test('AC-21 to AC-25: Security Evaluator Hardening & Route Protection', () => {
    const evalPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    assert.ok(fs.existsSync(evalPath));
    const evalContent = fs.readFileSync(evalPath, 'utf8');

    assert.ok(evalContent.includes('canViewAuditPlatform'));
    assert.ok(evalContent.includes('canRecordAuditEvent'));
    assert.ok(evalContent.includes('canManageSuspiciousAlerts'));
    assert.ok(evalContent.includes('canRunIntegrityVerification'));
    assert.ok(evalContent.includes('canManageAuditRules'));

    // Auditor Zero-Mutation check in Evaluator
    assert.ok(evalContent.includes('if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard'));

    // SecurityConfig matcher
    const configPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const configContent = fs.readFileSync(configPath, 'utf8');
    assert.ok(configContent.includes('/api/v1/support/audit-platform/**'));
});

test('AC-26 to AC-30: REST Controller & 13 Platform Endpoints', () => {
    const ctrlPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/audit/platform/controller/SupportAuditPlatformController.java');
    assert.ok(fs.existsSync(ctrlPath));
    const cContent = fs.readFileSync(ctrlPath, 'utf8');

    assert.ok(cContent.includes('@RequestMapping("/api/v1/support/audit-platform")'));
    assert.ok(cContent.includes('@PostMapping("/events")'));
    assert.ok(cContent.includes('@GetMapping("/events")'));
    assert.ok(cContent.includes('@GetMapping("/events/{eventId}")'));
    assert.ok(cContent.includes('@GetMapping("/sensitive-access/summary")'));
    assert.ok(cContent.includes('@GetMapping("/alerts")'));
    assert.ok(cContent.includes('@GetMapping("/alerts/{alertId}")'));
    assert.ok(cContent.includes('@PostMapping("/alerts/{alertId}/status")'));
    assert.ok(cContent.includes('@PostMapping("/integrity/verify")'));
    assert.ok(cContent.includes('@GetMapping("/integrity/runs")'));
    assert.ok(cContent.includes('@GetMapping("/integrity/runs/{runId}")'));
    assert.ok(cContent.includes('@GetMapping("/rules")'));
    assert.ok(cContent.includes('@PostMapping("/rules/{ruleId}")'));
    assert.ok(cContent.includes('@GetMapping("/catalog")'));
});

test('AC-31 to AC-35: Frontend Administrative Workspace & Real Client', () => {
    const feDir = path.join(REPO_ROOT, 'frontend/app/support-audit');
    assert.ok(fs.existsSync(path.join(feDir, 'index.html')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-audit.html')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-audit.css')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-audit.api.js')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-audit.js')));

    const apiContent = fs.readFileSync(path.join(feDir, 'support-audit.api.js'), 'utf8');
    assert.ok(apiContent.includes('/api/v1/support/audit-platform'));
    assert.ok(apiContent.includes('searchEvents'));
    assert.ok(apiContent.includes('getSensitiveAccessSummary'));
    assert.ok(apiContent.includes('listAlerts'));
    assert.ok(apiContent.includes('updateAlertStatus'));
    assert.ok(apiContent.includes('runIntegrityVerification'));
    assert.ok(apiContent.includes('listIntegrityRuns'));

    const htmlContent = fs.readFileSync(path.join(feDir, 'support-audit.html'), 'utf8');
    assert.ok(htmlContent.includes('Module 103'));
    assert.ok(htmlContent.includes('tab-explorer'));
    assert.ok(htmlContent.includes('tab-sensitive'));
    assert.ok(htmlContent.includes('tab-alerts'));
    assert.ok(htmlContent.includes('tab-integrity'));
    assert.ok(htmlContent.includes('tab-catalog'));
    assert.ok(htmlContent.includes('modalAlertStatus'));
});

