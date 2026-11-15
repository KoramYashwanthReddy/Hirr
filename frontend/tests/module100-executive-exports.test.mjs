// frontend/tests/module100-executive-exports.test.mjs
// Acceptance test suite for HirrApp Module 100 - Executive Dashboards, Company-Level Reports & Auditable Data Exports

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-08: Architecture Catalog & Implementation Map specify valid executive intelligence invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/executive-dashboards-reports-exports-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Executive Catalog must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, '100');
    assert.equal(content.summary.moduleCode, 'MOD-100');
    assert.ok(content.phase.includes('Phase 20'));
    assert.ok(content.summary.domains.includes('EXECUTIVE_DASHBOARDS'));
    assert.ok(content.summary.domains.includes('COMPANY_REPORTS'));
    assert.ok(content.summary.domains.includes('AUDITABLE_DATA_EXPORTS'));

    assert.ok(content.invariants.some(i => i.includes('No Competing Analytics Engine')));
    assert.ok(content.invariants.some(i => i.includes('Formula Injection Defense')));
    assert.ok(content.invariants.some(i => i.includes('Export Lifecycle Governance')));
    assert.ok(content.invariants.some(i => i.includes('Secure File Storage')));
    assert.ok(content.invariants.some(i => i.includes('Re-Authorization on Download')));
    assert.ok(content.invariants.some(i => i.includes('Tenant Isolation Enforcement')));
    assert.ok(content.invariants.some(i => i.includes('Auditor Zero-Mutation Guard')));
    assert.ok(content.invariants.some(i => i.includes('Zero Fabricated Metrics')));

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module100-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_14'), 'Must reference migration V295_14');
    assert.ok(mapContent.includes('/executive/overview'), 'Must document executive overview endpoint');
    assert.ok(mapContent.includes('/executive/company-health'), 'Must document company health endpoint');
    assert.ok(mapContent.includes('/executive/reports'), 'Must document company reports endpoint');
    assert.ok(mapContent.includes('/executive/exports'), 'Must document exports endpoint');
    assert.ok(mapContent.includes('/executive/exports/{exportId}/download'), 'Must document download endpoint');
    assert.ok(mapContent.includes('/executive/exports/audit'), 'Must document audit endpoint');
});

test('AC-09 to AC-15: Database Migration V295_14 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_14__executive_dashboards_company_reports_auditable_exports.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_14 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_executive_export_requests'), 'Must create export requests table');
    assert.ok(sql.includes('support_executive_export_audit_events'), 'Must create export audit events table');
    assert.ok(sql.includes('idx_seer_company_scope'), 'Must create scope index');
    assert.ok(sql.includes('idx_seer_status'), 'Must create status index');

    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/executive/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportExecutiveExportRequestEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportExecutiveExportAuditLogEntity.java')));

    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/executive/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportExecutiveExportRequestRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportExecutiveExportAuditLogRepository.java')));
});

test('AC-16 to AC-22: Domain DTOs, Service Contracts & Core Implementation', () => {
    const dtoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/executive/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'ExecutiveDashboardOverviewDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CompanySupportHealthDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CompanySupportReportRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CompanySupportReportResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateExportRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ExportRequestSummaryDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ExportDownloadDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ExportAuditLogDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ExecutiveMetricDefinitionDto.java')));

    const srvDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/executive/service');
    assert.ok(fs.existsSync(path.join(srvDir, 'SupportExecutiveDashboardExportService.java')));
    assert.ok(fs.existsSync(path.join(srvDir, 'impl/SupportExecutiveDashboardExportServiceImpl.java')));

    const srvCode = fs.readFileSync(path.join(srvDir, 'impl/SupportExecutiveDashboardExportServiceImpl.java'), 'utf8');
    assert.ok(srvCode.includes('getExecutiveOverview'), 'Must implement getExecutiveOverview');
    assert.ok(srvCode.includes('getCompanyHealthCards'), 'Must implement getCompanyHealthCards');
    assert.ok(srvCode.includes('getCompanyReport'), 'Must implement getCompanyReport');
    assert.ok(srvCode.includes('createExportRequest'), 'Must implement createExportRequest');
    assert.ok(srvCode.includes('downloadExport'), 'Must implement downloadExport');
    assert.ok(srvCode.includes('listExportAuditLogs'), 'Must implement listExportAuditLogs');
    assert.ok(srvCode.includes('getMetricDefinitions'), 'Must implement getMetricDefinitions');
});

test('AC-23 to AC-30: OWASP Formula Injection Neutralization & RFC 4180 CSV Compliant Security', () => {
    const utilPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/executive/util/ExecutiveExportCsvUtil.java');
    assert.ok(fs.existsSync(utilPath), 'ExecutiveExportCsvUtil must exist');

    const utilCode = fs.readFileSync(utilPath, 'utf8');
    assert.ok(utilCode.includes('sanitizeCell'), 'Must sanitize cell value');
    assert.ok(utilCode.includes("DANGEROUS_PREFIXES"), 'Must define dangerous prefixes');
    assert.ok(utilCode.includes("'='"), 'Must include = prefix');
    assert.ok(utilCode.includes("'+'"), 'Must include + prefix');
    assert.ok(utilCode.includes("'-'"), 'Must include - prefix');
    assert.ok(utilCode.includes("'@'"), 'Must include @ prefix');
    assert.ok(utilCode.includes("'\\t'"), 'Must include tab prefix');
    assert.ok(utilCode.includes("calculateSha256"), 'Must calculate SHA-256 digest');
    assert.ok(utilCode.includes("HexFormat"), 'Must format hex hash');
});

test('AC-31 to AC-38: Security Evaluator RBAC, Tenant Scoping & Auditor Zero-Mutation Guard', () => {
    const secPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    assert.ok(fs.existsSync(secPath), 'SupportSecurityEvaluator must exist');

    const secCode = fs.readFileSync(secPath, 'utf8');
    assert.ok(secCode.includes('canViewExecutiveDashboard'), 'Must declare canViewExecutiveDashboard');
    assert.ok(secCode.includes('canViewCompanySupportReports'), 'Must declare canViewCompanySupportReports');
    assert.ok(secCode.includes('canCreateSupportExports'), 'Must declare canCreateSupportExports');
    assert.ok(secCode.includes('canDownloadSupportExports'), 'Must declare canDownloadSupportExports');
    assert.ok(secCode.includes('canViewExportAuditLogs'), 'Must declare canViewExportAuditLogs');
    assert.ok(secCode.includes('isAuditorPrincipal(principal)'), 'Must check auditor zero-mutation in canCreateSupportExports');
});

test('AC-39 to AC-45: Frontend Administrative Workspace & Real REST Controller Endpoints', () => {
    const feDir = path.join(REPO_ROOT, 'frontend/app/support-executive');
    assert.ok(fs.existsSync(path.join(feDir, 'support-executive.api.js')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-executive.css')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-executive.html')));
    assert.ok(fs.existsSync(path.join(feDir, 'index.html')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-executive.js')));

    const html = fs.readFileSync(path.join(feDir, 'support-executive.html'), 'utf8');
    assert.ok(html.includes('tab-overview'), 'Must have Executive Overview tab');
    assert.ok(html.includes('tab-health'), 'Must have Company Health tab');
    assert.ok(html.includes('tab-reports'), 'Must have Company Reports tab');
    assert.ok(html.includes('tab-exports'), 'Must have Export Center tab');
    assert.ok(html.includes('tab-audit'), 'Must have Audit Logs tab');
    assert.ok(html.includes('metricModal'), 'Must have Metric Catalog Modal');

    const controllerPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/executive/controller/SupportExecutiveDashboardExportController.java');
    assert.ok(fs.existsSync(controllerPath), 'SupportExecutiveDashboardExportController must exist');
    const ctrlCode = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(ctrlCode.includes('@RequestMapping("/api/v1/support/analytics/executive")'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurity.canViewExecutiveDashboard()")'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurity.canCreateSupportExports()")'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurity.canDownloadSupportExports()")'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurity.canViewExportAuditLogs()")'));
});
