// frontend/tests/module98-intelligence-analytics.test.mjs
// Acceptance test suite for HirrApp Module 98 - SLA, Resolution, Escalation & Customer Experience Intelligence

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-08: Architecture Catalog & Implementation Map specify valid intelligence analytics invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/sla-resolution-experience-intelligence-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Intelligence Catalog must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, '98');
    assert.equal(content.summary.moduleCode, 'MOD-98');
    assert.ok(content.phase.includes('Phase 20'));
    assert.ok(content.summary.domains.includes('SLA'));
    assert.ok(content.summary.domains.includes('RESOLUTION'));
    assert.ok(content.summary.domains.includes('ESCALATION'));
    assert.ok(content.summary.domains.includes('CUSTOMER_EXPERIENCE'));
    assert.ok(content.summary.domains.includes('CROSS_DOMAIN'));

    assert.ok(content.invariants.some(i => i.includes('Authoritative SLA Integration')));
    assert.ok(content.invariants.some(i => i.includes('Explicit Denominators')));
    assert.ok(content.invariants.some(i => i.includes('No Fabricated Feedback')));
    assert.ok(content.invariants.some(i => i.includes('Event vs Ticket Distinction')));
    assert.ok(content.invariants.some(i => i.includes('Descriptive Non-Causal Analysis')));
    assert.ok(content.invariants.some(i => i.includes('Tenant Isolation')));

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module98-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_12'), 'Must reference migration V295_12');
    assert.ok(mapContent.includes('/sla/overview'), 'Must document SLA overview endpoint');
    assert.ok(mapContent.includes('/resolution/intelligence'), 'Must document resolution intelligence endpoint');
    assert.ok(mapContent.includes('/escalations'), 'Must document escalations endpoint');
    assert.ok(mapContent.includes('/customer-experience/overview'), 'Must document customer experience endpoint');
    assert.ok(mapContent.includes('/experience-resolution'), 'Must document cross-domain endpoint');
});

test('AC-09 to AC-15: Database Migration V295_12 & Domain Entities', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_12__sla_resolution_escalation_customer_experience_intelligence.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_12 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('idx_st_sla_comp'), 'Must create ticket resolution status index');
    assert.ok(sql.includes('idx_st_escalation_status'), 'Must create status priority index');
    assert.ok(sql.includes('support_intelligence_analytics_audit_events'), 'Must create intelligence audit events table');

    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/intelligence/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportIntelligenceAuditLogEntity.java')));

    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/intelligence/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportIntelligenceAuditLogRepository.java')));
});

test('AC-16 to AC-22: Domain DTOs & Service Contracts', () => {
    const dtoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/intelligence/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SlaIntelligenceOverviewDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SlaTrendsResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SlaBreakdownResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ResolutionIntelligenceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EscalationIntelligenceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CustomerExperienceOverviewDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CustomerExperienceTrendsResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CrossDomainIntelligenceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'IntelligenceMetricDefinitionDto.java')));

    const srvDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/intelligence/service');
    assert.ok(fs.existsSync(path.join(srvDir, 'SupportIntelligenceAnalyticsService.java')));
    assert.ok(fs.existsSync(path.join(srvDir, 'impl/SupportIntelligenceAnalyticsServiceImpl.java')));

    const srvCode = fs.readFileSync(path.join(srvDir, 'impl/SupportIntelligenceAnalyticsServiceImpl.java'), 'utf8');
    assert.ok(srvCode.includes('getSlaOverview'), 'Must implement getSlaOverview');
    assert.ok(srvCode.includes('getResolutionIntelligence'), 'Must implement getResolutionIntelligence');
    assert.ok(srvCode.includes('getEscalationIntelligence'), 'Must implement getEscalationIntelligence');
    assert.ok(srvCode.includes('getCustomerExperienceOverview'), 'Must implement getCustomerExperienceOverview');
    assert.ok(srvCode.includes('getCrossDomainAnalysis'), 'Must implement getCrossDomainAnalysis');
    assert.ok(srvCode.includes('resolveEffectiveCompanyScope'), 'Must enforce tenant isolation');
});

test('AC-23 to AC-28: REST API Controller & Security Evaluator', () => {
    const ctlPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/intelligence/controller/SupportIntelligenceAnalyticsController.java');
    assert.ok(fs.existsSync(ctlPath), 'SupportIntelligenceAnalyticsController must exist');

    const ctlCode = fs.readFileSync(ctlPath, 'utf8');
    assert.ok(ctlCode.includes('@GetMapping("/sla/overview")'));
    assert.ok(ctlCode.includes('@GetMapping("/sla/trends")'));
    assert.ok(ctlCode.includes('@GetMapping("/sla/breakdown")'));
    assert.ok(ctlCode.includes('@GetMapping("/resolution/intelligence")'));
    assert.ok(ctlCode.includes('@GetMapping("/escalations")'));
    assert.ok(ctlCode.includes('@GetMapping("/customer-experience/overview")'));
    assert.ok(ctlCode.includes('@GetMapping("/customer-experience/trends")'));
    assert.ok(ctlCode.includes('@GetMapping("/experience-resolution")'));
    assert.ok(ctlCode.includes('@GetMapping("/intelligence/metric-definitions")'));

    const secPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secCode = fs.readFileSync(secPath, 'utf8');
    assert.ok(secCode.includes('canViewSlaAnalytics'), 'Must include canViewSlaAnalytics');
    assert.ok(secCode.includes('canViewResolutionIntelligence'), 'Must include canViewResolutionIntelligence');
    assert.ok(secCode.includes('canViewEscalationAnalytics'), 'Must include canViewEscalationAnalytics');
    assert.ok(secCode.includes('canViewCustomerExperienceAnalytics'), 'Must include canViewCustomerExperienceAnalytics');
    assert.ok(secCode.includes('canViewCrossDomainIntelligence'), 'Must include canViewCrossDomainIntelligence');
});

test('AC-29 to AC-35: Functional Frontend UI in frontend/app/support-intelligence/', () => {
    const appDir = path.join(REPO_ROOT, 'frontend/app/support-intelligence');
    assert.ok(fs.existsSync(path.join(appDir, 'index.html')));
    assert.ok(fs.existsSync(path.join(appDir, 'support-intelligence.html')));
    assert.ok(fs.existsSync(path.join(appDir, 'support-intelligence.css')));
    assert.ok(fs.existsSync(path.join(appDir, 'support-intelligence.api.js')));
    assert.ok(fs.existsSync(path.join(appDir, 'support-intelligence.js')));

    const htmlContent = fs.readFileSync(path.join(appDir, 'index.html'), 'utf8');
    assert.ok(htmlContent.includes('Module 98'), 'UI must show Module 98 badge');
    assert.ok(htmlContent.includes('Phase 20: Analytics & BI'), 'UI must show Phase 20 badge');
    assert.ok(htmlContent.includes('data-tab="sla"'), 'UI must contain SLA tab');
    assert.ok(htmlContent.includes('data-tab="resolution"'), 'UI must contain Resolution tab');
    assert.ok(htmlContent.includes('data-tab="escalations"'), 'UI must contain Escalations tab');
    assert.ok(htmlContent.includes('data-tab="experience"'), 'UI must contain Customer Experience tab');
    assert.ok(htmlContent.includes('data-tab="crossdomain"'), 'UI must contain Cross-Domain tab');
    assert.ok(htmlContent.includes('Notice: Cross-domain correlations'), 'UI must contain non-causal disclaimer');

    const apiContent = fs.readFileSync(path.join(appDir, 'support-intelligence.api.js'), 'utf8');
    assert.ok(apiContent.includes('/sla/overview'));
    assert.ok(apiContent.includes('/resolution/intelligence'));
    assert.ok(apiContent.includes('/escalations'));
    assert.ok(apiContent.includes('/customer-experience/overview'));
    assert.ok(apiContent.includes('/experience-resolution'));
    assert.ok(apiContent.includes('/intelligence/metric-definitions'));
});
