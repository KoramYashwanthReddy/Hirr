import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { resolve } from 'node:path';

const basePath = resolve(process.cwd(), 'frontend/app/admin/contract-governance');

test('Module 11: Contract Governance component files exist', () => {
  assert.ok(existsSync(resolve(basePath, 'api.js')), 'api.js must exist');
  assert.ok(existsSync(resolve(basePath, 'style.css')), 'style.css must exist');
  assert.ok(existsSync(resolve(basePath, 'index.html')), 'index.html must exist');
  assert.ok(existsSync(resolve(basePath, 'script.js')), 'script.js must exist');
});

test('Module 11: Contract Governance API exports all required endpoints', () => {
  const content = readFileSync(resolve(basePath, 'api.js'), 'utf-8');
  assert.match(content, /getSummary:\s*async/, 'getSummary method must be exported');
  assert.match(content, /getAllContracts:\s*async/, 'getAllContracts method must be exported');
  assert.match(content, /getContractById:\s*async/, 'getContractById method must be exported');
  assert.match(content, /validateContractGovernance:\s*async/, 'validateContractGovernance method must be exported');
  assert.match(content, /checkCompatibility:\s*async/, 'checkCompatibility method must be exported');
});

test('Module 11: HTML template defines 5 contract governance tabs', () => {
  const content = readFileSync(resolve(basePath, 'index.html'), 'utf-8');
  assert.match(content, /data-tab="tab-contract-overview"/, 'tab-contract-overview must exist');
  assert.match(content, /data-tab="tab-contract-inventory"/, 'tab-contract-inventory must exist');
  assert.match(content, /data-tab="tab-contract-standards"/, 'tab-contract-standards must exist');
  assert.match(content, /data-tab="tab-contract-compatibility"/, 'tab-contract-compatibility must exist');
  assert.match(content, /data-tab="tab-contract-validation"/, 'tab-contract-validation must exist');
  assert.match(content, /id="contract-drawer"/, 'Slide-in contract drawer must be present');
});

test('Module 11: Script binds tab switching, filters, and compatibility check', () => {
  const content = readFileSync(resolve(basePath, 'script.js'), 'utf-8');
  assert.match(content, /export async function initContractGovernanceCenter/, 'init function must be exported');
  assert.match(content, /bindTabs/, 'bindTabs must be implemented');
  assert.match(content, /bindFilterEvents/, 'bindFilterEvents must be implemented');
  assert.match(content, /openContractDrawer/, 'openContractDrawer must be implemented');
  assert.match(content, /bindCompatibilityEvents/, 'bindCompatibilityEvents must be implemented');
});

test('Module 11: Stylesheet provides modular styling for metrics, tables, and drawers', () => {
  const content = readFileSync(resolve(basePath, 'style.css'), 'utf-8');
  assert.match(content, /\.contracts-container/, 'contracts container class must exist');
  assert.match(content, /\.contracts-metric-grid/, 'metric grid class must exist');
  assert.match(content, /\.badge-verified/, 'verified badge must exist');
  assert.match(content, /\.drawer-content/, 'drawer styling must exist');
});

