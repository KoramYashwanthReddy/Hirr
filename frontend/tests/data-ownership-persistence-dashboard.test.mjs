import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { resolve } from 'node:path';

const basePath = resolve(process.cwd(), 'frontend/app/admin/persistence-governance');

test('Module 13: Persistence Governance component files exist', () => {
  assert.ok(existsSync(resolve(basePath, 'api.js')), 'api.js must exist');
  assert.ok(existsSync(resolve(basePath, 'style.css')), 'style.css must exist');
  assert.ok(existsSync(resolve(basePath, 'index.html')), 'index.html must exist');
  assert.ok(existsSync(resolve(basePath, 'script.js')), 'script.js must exist');
});

test('Module 13: Persistence Governance API exports all required endpoints', () => {
  const content = readFileSync(resolve(basePath, 'api.js'), 'utf-8');
  assert.match(content, /getSummary:\s*async/, 'getSummary method must be exported');
  assert.match(content, /getAllDomains:\s*async/, 'getAllDomains method must be exported');
  assert.match(content, /getDomainById:\s*async/, 'getDomainById method must be exported');
  assert.match(content, /getCrossDomainDependencies:\s*async/, 'getCrossDomainDependencies method must be exported');
  assert.match(content, /validatePersistenceGovernance:\s*async/, 'validatePersistenceGovernance method must be exported');
});

test('Module 13: HTML template defines 5 persistence governance tabs', () => {
  const content = readFileSync(resolve(basePath, 'index.html'), 'utf-8');
  assert.match(content, /data-tab="tab-persistence-overview"/, 'tab-persistence-overview must exist');
  assert.match(content, /data-tab="tab-persistence-domains"/, 'tab-persistence-domains must exist');
  assert.match(content, /data-tab="tab-persistence-dependencies"/, 'tab-persistence-dependencies must exist');
  assert.match(content, /data-tab="tab-persistence-tenancy"/, 'tab-persistence-tenancy must exist');
  assert.match(content, /data-tab="tab-persistence-validation"/, 'tab-persistence-validation must exist');
  assert.match(content, /id="domain-drawer"/, 'Slide-in domain drawer must be present');
});

test('Module 13: Script binds tab switching, filters, and renders dependencies', () => {
  const content = readFileSync(resolve(basePath, 'script.js'), 'utf-8');
  assert.match(content, /export async function initPersistenceGovernanceCenter/, 'init function must be exported');
  assert.match(content, /bindTabs/, 'bindTabs must be implemented');
  assert.match(content, /bindFilterEvents/, 'bindFilterEvents must be implemented');
  assert.match(content, /openDomainDrawer/, 'openDomainDrawer must be implemented');
  assert.match(content, /renderDependenciesTable/, 'renderDependenciesTable must be implemented');
});

test('Module 13: Stylesheet provides modular styling for metrics, tables, and drawers', () => {
  const content = readFileSync(resolve(basePath, 'style.css'), 'utf-8');
  assert.match(content, /\.persistence-container/, 'persistence container class must exist');
  assert.match(content, /\.persistence-metric-grid/, 'metric grid class must exist');
  assert.match(content, /\.badge-implemented/, 'implemented badge must exist');
  assert.match(content, /\.drawer-content/, 'drawer styling must exist');
});

