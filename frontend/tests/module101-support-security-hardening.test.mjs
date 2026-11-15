// frontend/tests/module101-support-security-hardening.test.mjs
// Acceptance test suite for HirrApp Module 101 - End-to-End Support Security Audit & Authorization Hardening

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-05: Architecture Catalog & Security Implementation Map specify verified findings & invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/support-security-audit-authorization-hardening-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Security Catalog must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, '101');
    assert.equal(content.summary.moduleCode, 'MOD-101');
    assert.ok(content.phase.includes('Phase 21'));
    assert.ok(content.summary.domains.includes('SECURITY_AUDIT'));
    assert.ok(content.summary.domains.includes('AUTHORIZATION_HARDENING'));
    assert.ok(content.summary.domains.includes('TENANT_ISOLATION_DEFENSE'));

    assert.ok(content.invariants.some(i => i.includes('Deny-by-Default Authorization')));
    assert.ok(content.invariants.some(i => i.includes('Authoritative Server-Side Scoping')));
    assert.ok(content.invariants.some(i => i.includes('Anti-IDOR Object Verification')));
    assert.ok(content.invariants.some(i => i.includes('Auditor Zero-Mutation Guard')));
    assert.ok(content.invariants.some(i => i.includes('Formula Injection Defense')));
    assert.ok(content.invariants.some(i => i.includes('Cryptographic Integrity')));
    assert.ok(content.invariants.some(i => i.includes('Immutable Security Audit Trail')));
    assert.ok(content.invariants.some(i => i.includes('Zero Sensitive Data Exposure')));

    // Check findings register
    assert.ok(content.summary.findingsClassification.length >= 8);
    assert.ok(content.summary.findingsClassification.some(f => f.findingId === 'SEC-01' && f.cwe === 'CWE-862'));
    assert.ok(content.summary.findingsClassification.some(f => f.findingId === 'SEC-02' && f.cwe === 'CWE-639'));
    assert.ok(content.summary.findingsClassification.some(f => f.findingId === 'SEC-03' && f.cwe === 'CWE-284'));
    assert.ok(content.summary.findingsClassification.some(f => f.findingId === 'SEC-04' && f.cwe === 'CWE-1236'));
    assert.ok(content.summary.findingsClassification.some(f => f.findingId === 'SEC-05' && f.cwe === 'CWE-250'));
    assert.ok(content.summary.findingsClassification.some(f => f.findingId === 'SEC-06' && f.cwe === 'CWE-200'));
    assert.ok(content.summary.findingsClassification.some(f => f.findingId === 'SEC-07' && f.cwe === 'CWE-770'));
    assert.ok(content.summary.findingsClassification.some(f => f.findingId === 'SEC-08' && f.cwe === 'CWE-918'));

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module101-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_15'), 'Must reference migration V295_15');
    assert.ok(mapContent.includes('/support/security/posture'), 'Must document posture endpoint');
    assert.ok(mapContent.includes('/support/security/findings'), 'Must document findings endpoint');
    assert.ok(mapContent.includes('/support/security/events'), 'Must document events endpoint');
    assert.ok(mapContent.includes('/support/security/evaluate-access'), 'Must document evaluate-access endpoint');
});

test('AC-06 to AC-10: Database Migration V295_15 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_15__support_security_audit_authorization_hardening.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_15 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_security_audit_events'), 'Must create audit events table');
    assert.ok(sql.includes('support_security_findings'), 'Must create security findings table');
    assert.ok(sql.includes('idx_ssae_event_id'), 'Must create event_id index');
    assert.ok(sql.includes('idx_ssae_company_scope'), 'Must create company_scope index');
    assert.ok(sql.includes('idx_ssf_finding_id'), 'Must create finding_id index');
    assert.ok(sql.includes('SEC-01'), 'Must seed SEC-01');
    assert.ok(sql.includes('SEC-08'), 'Must seed SEC-08');

    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/security/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportSecurityAuditEventEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportSecurityFindingEntity.java')));

    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/security/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportSecurityAuditEventRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportSecurityFindingRepository.java')));
});

test('AC-11 to AC-18: Domain DTOs, Service Contracts & Hardening Logic', () => {
    const dtoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/security/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SecurityPostureSummaryDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SecurityFindingDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'VerifyFindingRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SecurityAuditEventDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EvaluateAccessRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EvaluateAccessResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RecordSecurityViolationRequest.java')));

    const srvDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/security/service');
    assert.ok(fs.existsSync(path.join(srvDir, 'SupportSecurityHardeningService.java')));
    assert.ok(fs.existsSync(path.join(srvDir, 'impl/SupportSecurityHardeningServiceImpl.java')));

    const srvCode = fs.readFileSync(path.join(srvDir, 'impl/SupportSecurityHardeningServiceImpl.java'), 'utf8');
    assert.ok(srvCode.includes('getSecurityPostureSummary'), 'Must implement getSecurityPostureSummary');
    assert.ok(srvCode.includes('listSecurityFindings'), 'Must implement listSecurityFindings');
    assert.ok(srvCode.includes('verifyFinding'), 'Must implement verifyFinding');
    assert.ok(srvCode.includes('evaluateAccess'), 'Must implement evaluateAccess');
    assert.ok(srvCode.includes('CROSS_TENANT_ACCESS_BLOCKED'), 'Must record cross-tenant violation');
    assert.ok(srvCode.includes('AUDITOR_MUTATION_BLOCKED'), 'Must record auditor mutation violation');
});

test('AC-19 to AC-24: SecurityEvaluator Hardening & Auditor Zero-Mutation Guard', () => {
    const secPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    assert.ok(fs.existsSync(secPath), 'SupportSecurityEvaluator must exist');

    const secCode = fs.readFileSync(secPath, 'utf8');
    assert.ok(secCode.includes('canViewSecurityFindings'), 'Must define canViewSecurityFindings');
    assert.ok(secCode.includes('canManageSecurityFindings'), 'Must define canManageSecurityFindings');
    assert.ok(secCode.includes('canViewSecurityAuditEvents'), 'Must define canViewSecurityAuditEvents');
    assert.ok(secCode.includes('canTriggerSecurityScan'), 'Must define canTriggerSecurityScan');
    assert.ok(secCode.includes('canRemediateSecurityFinding'), 'Must define canRemediateSecurityFinding');

    // Verify Auditor Zero-Mutation Guard is enforced
    assert.ok(secCode.includes('if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard'));
});

test('AC-25 to AC-30: Spring Security Config Hardening & REST Controller', () => {
    const configPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const configCode = fs.readFileSync(configPath, 'utf8');
    assert.ok(configCode.includes('/api/v1/support/security/findings/*/verify'), 'Must explicitly protect verify finding endpoint');
    assert.ok(configCode.includes('/api/v1/support/security/**'), 'Must explicitly protect security endpoints');

    const ctrlPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/security/controller/SupportSecurityHardeningController.java');
    assert.ok(fs.existsSync(ctrlPath), 'SupportSecurityHardeningController must exist');
    const ctrlCode = fs.readFileSync(ctrlPath, 'utf8');
    assert.ok(ctrlCode.includes('@RequestMapping("/api/v1/support/security")'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurity.canViewSecurityFindings()")'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurity.canManageSecurityFindings()")'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurity.canViewSecurityAuditEvents()")'));
});

test('AC-31 to AC-35: Frontend Administrative Workspace & Real Integration', () => {
    const feDir = path.join(REPO_ROOT, 'frontend/app/support-security');
    assert.ok(fs.existsSync(path.join(feDir, 'support-security.api.js')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-security.css')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-security.html')));
    assert.ok(fs.existsSync(path.join(feDir, 'index.html')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-security.js')));

    const html = fs.readFileSync(path.join(feDir, 'support-security.html'), 'utf8');
    assert.ok(html.includes('tab-overview'), 'Must have Invariants Overview tab');
    assert.ok(html.includes('tab-findings'), 'Must have Findings Register tab');
    assert.ok(html.includes('tab-events'), 'Must have Audit Events tab');
    assert.ok(html.includes('tab-evaluator'), 'Must have Evaluator tab');
});

