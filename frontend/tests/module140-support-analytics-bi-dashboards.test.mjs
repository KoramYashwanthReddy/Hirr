import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT_DIR = path.resolve(__dirname, '..', '..');

test('Module 140 — Phase One Audit Deliverable, Catalog & SQL Migration V295_54 exist and define INV-ABI-01..08', () => {
  const auditPath = path.join(ROOT_DIR, 'docs', 'audits', 'module140-implementation-map.md');
  assert.ok(fs.existsSync(auditPath), 'Phase One audit map module140-implementation-map.md must exist');

  const catalogPath = path.join(
    ROOT_DIR,
    'src',
    'main',
    'resources',
    'architecture',
    'support-analytics-bi-executive-dashboards-catalog.json'
  );
  assert.ok(fs.existsSync(catalogPath), 'Module 140 architecture catalog JSON must exist');
  const catalogText = fs.readFileSync(catalogPath, 'utf-8');
  assert.match(catalogText, /Module 137/);
  assert.match(catalogText, /Module 138/);
  assert.match(catalogText, /Module 139/);
  const catalog = JSON.parse(catalogText);
  assert.equal(catalog.moduleId, 'MODULE_140');
  assert.equal(catalog.invariants.length, 8);
  assert.equal(catalog.roleDashboards.length, 4);

  const sqlPath = path.join(
    ROOT_DIR,
    'src',
    'main',
    'resources',
    'db',
    'manual',
    'V295_54__support_analytics_bi_executive_performance_dashboards.sql'
  );
  assert.ok(fs.existsSync(sqlPath), 'SQL migration V295_54 must exist');
  const sqlContent = fs.readFileSync(sqlPath, 'utf-8');
  assert.match(sqlContent, /CREATE TABLE IF NOT EXISTS app_support_bi_export_jobs/);
  assert.match(sqlContent, /CREATE TABLE IF NOT EXISTS app_support_bi_audit_ledger/);
});

test('Module 140 — Backend Service & Controller implement Role Dashboards, Zero-Denominator SLA Guard & Cross-Module BI', () => {
  const servicePath = path.join(
    ROOT_DIR,
    'src',
    'main',
    'java',
    'com',
    'hyrrapp',
    'modules',
    'support',
    'analytics',
    'bi',
    'service',
    'impl',
    'SupportBiExecutiveAnalyticsServiceImpl.java'
  );
  assert.ok(fs.existsSync(servicePath), 'SupportBiExecutiveAnalyticsServiceImpl.java must exist');
  const serviceCode = fs.readFileSync(servicePath, 'utf-8');

  assert.match(serviceCode, /UNAVAILABLE_NO_ELIGIBLE_RECORDS/);
  assert.match(serviceCode, /AUTOMATED_SENDER_ROLES/);
  assert.match(serviceCode, /excludedImpossibleTimestampCount/);
  assert.match(serviceCode, /computeCrossModuleEffectiveness/);
  assert.match(serviceCode, /sanitizeCsvCell/);

  const controllerPath = path.join(
    ROOT_DIR,
    'src',
    'main',
    'java',
    'com',
    'hyrrapp',
    'modules',
    'support',
    'analytics',
    'bi',
    'controller',
    'SupportBiExecutiveAnalyticsController.java'
  );
  assert.ok(fs.existsSync(controllerPath), 'SupportBiExecutiveAnalyticsController.java must exist');
  const controllerCode = fs.readFileSync(controllerPath, 'utf-8');
  assert.match(controllerCode, /\/api\/v1\/support\/analytics\/bi/);
  assert.match(controllerCode, /canAccessSupportBiDashboard/);
  assert.match(controllerCode, /canExportSupportBiAnalytics/);
});

test('Module 140 — React BI & Executive Support Workspace provides accessible dashboards and support APIs', () => {
  assertSupportModuleReactSurface({
    roles: ['support-manager', 'support-lead', 'support-admin'],
    requiredApiPatterns: ['/api/v1/support/'],
    requireAuditorGuard: true
  });
});

