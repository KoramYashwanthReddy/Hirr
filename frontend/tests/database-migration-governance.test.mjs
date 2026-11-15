import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { resolve } from 'node:path';

const basePath = resolve(process.cwd(), 'frontend/app/admin/database-migrations');

test('Module 14: Migration Governance UI component files exist', () => {
  assert.ok(existsSync(resolve(basePath, 'api.js')), 'api.js must exist');
  assert.ok(existsSync(resolve(basePath, 'style.css')), 'style.css must exist');
  assert.ok(existsSync(resolve(basePath, 'index.html')), 'index.html must exist');
  assert.ok(existsSync(resolve(basePath, 'script.js')), 'script.js must exist');
});

test('Module 14: Migration Governance API exports all required endpoints', () => {
  const content = readFileSync(resolve(basePath, 'api.js'), 'utf-8');
  assert.match(content, /getSummary:\s*async/, 'getSummary method must be exported');
  assert.match(content, /getCatalog:\s*async/, 'getCatalog method must be exported');
  assert.match(content, /getMigrationById:\s*async/, 'getMigrationById method must be exported');
  assert.match(content, /getCompatibilityMatrix:\s*async/, 'getCompatibilityMatrix method must be exported');
  assert.match(content, /validateSchemaParity:\s*async/, 'validateSchemaParity method must be exported');
  assert.match(content, /verifyMigrationsSafety:\s*async/, 'verifyMigrationsSafety method must be exported');
});

test('Module 14: HTML template defines migration tabs, metrics, and details drawer', () => {
  const content = readFileSync(resolve(basePath, 'index.html'), 'utf-8');
  assert.match(content, /data-tab="registry"/, 'registry tab must exist');
  assert.match(content, /data-tab="compatibility"/, 'compatibility tab must exist');
  assert.match(content, /data-tab="safety"/, 'safety tab must exist');
  assert.match(content, /data-tab="policies"/, 'policies tab must exist');
  assert.match(content, /id="migration-drawer"/, 'Slide-in migration drawer must be present');
  assert.match(content, /id="filter-search"/, 'Filter search input must be present');
  assert.match(content, /id="filter-domain"/, 'Filter domain select must be present');
});

test('Module 14: Script implements filter logic, drawer controls, and report rendering', () => {
  const content = readFileSync(resolve(basePath, 'script.js'), 'utf-8');
  assert.match(content, /export async function initMigrationGovernanceCenter/, 'init function must be exported');
  assert.match(content, /setupTabs/, 'setupTabs must be implemented');
  assert.match(content, /setupFilters/, 'setupFilters must be implemented');
  assert.match(content, /setupDrawer/, 'setupDrawer must be implemented');
  assert.match(content, /openMigrationDetails/, 'openMigrationDetails must be implemented');
  assert.match(content, /renderSafetyReport/, 'renderSafetyReport must be implemented');
});

test('Module 14: Stylesheet provides modular styling for metrics, status pills, and code block', () => {
  const content = readFileSync(resolve(basePath, 'style.css'), 'utf-8');
  assert.match(content, /\.migration-container/, 'migration container class must exist');
  assert.match(content, /\.migration-metric-grid/, 'metric grid class must exist');
  assert.match(content, /\.status-pill\.applied/, 'applied status pill must exist');
  assert.match(content, /\.drawer/, 'drawer styling must exist');
  assert.match(content, /\.code-block/, 'code block styling must exist');
});

