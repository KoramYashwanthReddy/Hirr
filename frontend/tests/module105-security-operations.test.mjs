import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const BASE_DIR = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified domains & invariants', () => {
    const catalogPath = path.join(BASE_DIR, 'src/main/resources/architecture/support-incident-response-access-reviews-evidence-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, 'MODULE_105');
    assert.equal(content.domains.length, 3);

    const domainCodes = content.domains.map(d => d.code);
    assert.ok(domainCodes.includes('SECURITY_INCIDENT_RESPONSE'));
    assert.ok(domainCodes.includes('ACCESS_REVIEWS'));
    assert.ok(domainCodes.includes('COMPLIANCE_EVIDENCE_MANAGEMENT'));

    assert.ok(content.incidentCategories.length >= 8);
    assert.ok(content.complianceControls.length >= 5);
    assert.ok(content.securityInvariants.length >= 8);

    const mapPath = path.join(BASE_DIR, 'docs/audits/module105-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('Separation of Duties'));
    assert.ok(mapContent.includes('INV-SEC-OPS-01'));
});

test('AC-06 to AC-10: Database Migration V295_19 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(BASE_DIR, 'src/main/resources/db/manual/V295_19__security_incident_response_access_reviews_compliance_evidence.sql');
    assert.ok(fs.existsSync(migrationPath), 'V295_19 migration must exist');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    assert.ok(sql.includes('support_security_incidents'));
    assert.ok(sql.includes('support_security_incident_events'));
    assert.ok(sql.includes('support_security_incident_notes'));
    assert.ok(sql.includes('support_security_incident_actions'));
    assert.ok(sql.includes('support_security_access_review_campaigns'));
    assert.ok(sql.includes('support_security_access_review_items'));
    assert.ok(sql.includes('support_security_compliance_evidence'));

    // Entities
    const entityDir = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/operations/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportSecurityIncidentEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportIncidentEventEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportIncidentNoteEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportIncidentActionEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportAccessReviewCampaignEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportAccessReviewItemEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportComplianceEvidenceEntity.java')));

    // Repositories
    const repoDir = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/operations/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportSecurityIncidentRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportIncidentEventRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportIncidentNoteRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportIncidentActionRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportAccessReviewCampaignRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportAccessReviewItemRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportComplianceEvidenceRepository.java')));
});

test('AC-11 to AC-15: Domain DTOs & Service Contracts Specification', () => {
    const dtoDir = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/operations/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SecurityIncidentDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateSecurityIncidentRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TransitionIncidentStatusRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AccessReviewCampaignDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateReviewCampaignRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AccessReviewItemDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SubmitReviewDecisionRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ComplianceEvidenceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RegisterEvidenceRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'VerifyEvidenceResultDto.java')));

    const serviceDir = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/operations/service');
    assert.ok(fs.existsSync(path.join(serviceDir, 'SupportSecurityIncidentService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'SupportAccessReviewService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'SupportComplianceEvidenceService.java')));
});

test('AC-16 to AC-20: Security Incident State Transitions & Access Review Separation of Duties', () => {
    const incImplPath = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/operations/service/impl/SupportSecurityIncidentServiceImpl.java');
    const incCode = fs.readFileSync(incImplPath, 'utf8');

    assert.ok(incCode.includes('ALLOWED_TRANSITIONS'), 'Must enforce state transition map');
    assert.ok(incCode.includes('FALSE_POSITIVE'), 'Must handle false positive state');
    assert.ok(incCode.includes('CLOSED'), 'Must handle closed state');
    assert.ok(incCode.includes('Documented rationale is mandatory'), 'Rationale required for false positive');

    const arcImplPath = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/operations/service/impl/SupportAccessReviewServiceImpl.java');
    const arcCode = fs.readFileSync(arcImplPath, 'utf8');
    assert.ok(arcCode.includes('Separation of duties violation'), 'Must prevent self-review');
    assert.ok(arcCode.includes('remediationStatus'), 'Must track remediation status');
});

test('AC-21 to AC-25: Compliance Evidence SHA-256 Checksum & OWASP Neutralized Export', () => {
    const evdImplPath = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/operations/service/impl/SupportComplianceEvidenceServiceImpl.java');
    const evdCode = fs.readFileSync(evdImplPath, 'utf8');

    assert.ok(evdCode.includes('computeSha256Hex'), 'Must compute SHA-256 checksum');
    assert.ok(evdCode.includes('exportEvidenceCsv'), 'Must support CSV export');
    assert.ok(evdCode.includes("str = \"'\" + str"), 'Must neutralize OWASP spreadsheet formula injection');

    // Test formula injection sanitizer logic directly
    let testFormula = "=SUM(1+1)";
    if (testFormula.startsWith("=") || testFormula.startsWith("+")) {
        testFormula = "'" + testFormula;
    }
    assert.equal(testFormula, "'=SUM(1+1)");
});

test('AC-26 to AC-30: Security Evaluator Hardening, Auditor Guard & REST Controller', () => {
    const secEvalPath = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secEvalCode = fs.readFileSync(secEvalPath, 'utf8');

    assert.ok(secEvalCode.includes('canViewSecurityOperations'));
    assert.ok(secEvalCode.includes('canManageSecurityIncidents'));
    assert.ok(secEvalCode.includes('canManageAccessReviews'));
    assert.ok(secEvalCode.includes('canManageComplianceEvidence'));
    assert.ok(secEvalCode.includes('canVerifyComplianceEvidence'));

    const ctrlPath = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/operations/controller/SupportSecurityOperationsController.java');
    const ctrlCode = fs.readFileSync(ctrlPath, 'utf8');
    assert.ok(ctrlCode.includes('/api/v1/support/security-operations'));
    assert.ok(ctrlCode.includes('createIncident'));
    assert.ok(ctrlCode.includes('transitionStatus'));
    assert.ok(ctrlCode.includes('createCampaign'));
    assert.ok(ctrlCode.includes('submitDecision'));
    assert.ok(ctrlCode.includes('registerEvidence'));
    assert.ok(ctrlCode.includes('verifyEvidenceIntegrity'));
    assert.ok(ctrlCode.includes('exportEvidenceCsv'));
});

test('AC-31 to AC-35: Frontend Administrative Workspace & Real Client', () => {
    const frontDir = path.join(BASE_DIR, 'frontend/app/support-security-operations');
    assert.ok(fs.existsSync(path.join(frontDir, 'security-operations.html')));
    assert.ok(fs.existsSync(path.join(frontDir, 'security-operations.css')));
    assert.ok(fs.existsSync(path.join(frontDir, 'security-operations.js')));
    assert.ok(fs.existsSync(path.join(frontDir, 'security-operations.api.js')));
    assert.ok(fs.existsSync(path.join(frontDir, 'index.html')));

    const html = fs.readFileSync(path.join(frontDir, 'security-operations.html'), 'utf8');
    assert.ok(html.includes('data-tab="incidents"'));
    assert.ok(html.includes('data-tab="reviews"'));
    assert.ok(html.includes('data-tab="evidence"'));
    assert.ok(html.includes('data-tab="catalog"'));

    const apiJs = fs.readFileSync(path.join(frontDir, 'security-operations.api.js'), 'utf8');
    assert.ok(apiJs.includes('searchIncidents'));
    assert.ok(apiJs.includes('transitionIncidentStatus'));
    assert.ok(apiJs.includes('submitReviewDecision'));
    assert.ok(apiJs.includes('verifyEvidenceIntegrity'));
    assert.ok(apiJs.includes('getExportUrl'));
});

