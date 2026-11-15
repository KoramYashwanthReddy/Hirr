import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { resolve } from 'node:path';

const basePath = resolve(process.cwd(), 'frontend/app/admin/support-identity');

test('Module 16: Support Identity UI component files exist', () => {
  assert.ok(existsSync(resolve(basePath, 'api.js')), 'api.js must exist');
  assert.ok(existsSync(resolve(basePath, 'style.css')), 'style.css must exist');
  assert.ok(existsSync(resolve(basePath, 'index.html')), 'index.html must exist');
  assert.ok(existsSync(resolve(basePath, 'script.js')), 'script.js must exist');
});

test('Module 16: Support Identity API exports all required endpoints', () => {
  const content = readFileSync(resolve(basePath, 'api.js'), 'utf-8');
  assert.match(content, /getSummary:\s*async/, 'getSummary method must be exported');
  assert.match(content, /getRolesCatalog:\s*async/, 'getRolesCatalog method must be exported');
  assert.match(content, /getAssignments:\s*async/, 'getAssignments method must be exported');
  assert.match(content, /getAssignmentById:\s*async/, 'getAssignmentById method must be exported');
  assert.match(content, /createAssignment:\s*async/, 'createAssignment method must be exported');
  assert.match(content, /updateAssignmentStatus:\s*async/, 'updateAssignmentStatus method must be exported');
  assert.match(content, /getAuditHistory:\s*async/, 'getAuditHistory method must be exported');
});

test('Module 16: HTML template defines tabs, metric cards, and drawers', () => {
  const content = readFileSync(resolve(basePath, 'index.html'), 'utf-8');
  assert.match(content, /data-tab="assignments"/, 'assignments tab must exist');
  assert.match(content, /data-tab="catalog"/, 'catalog tab must exist');
  assert.match(content, /data-tab="audit"/, 'audit tab must exist');
  assert.match(content, /data-tab="guardrails"/, 'guardrails tab must exist');
  assert.match(content, /id="identity-drawer"/, 'Slide-in identity drawer must be present');
  assert.match(content, /id="grant-drawer"/, 'Grant role drawer must be present');
  assert.match(content, /id="btn-open-grant"/, 'Open grant button must be present');
});

test('Module 16: Script implements filter logic, grant handling, and status transitions', () => {
  const content = readFileSync(resolve(basePath, 'script.js'), 'utf-8');
  assert.match(content, /export async function initSupportIdentityCenter/, 'init function must be exported');
  assert.match(content, /setupTabs/, 'setupTabs must be implemented');
  assert.match(content, /setupFilters/, 'setupFilters must be implemented');
  assert.match(content, /setupDrawers/, 'setupDrawers must be implemented');
  assert.match(content, /setupGrantForm/, 'setupGrantForm must be implemented');
  assert.match(content, /handleStatusChange/, 'handleStatusChange must be implemented');
});

test('Module 16: Stylesheet provides modular styling for metrics, status pills, and forms', () => {
  const content = readFileSync(resolve(basePath, 'style.css'), 'utf-8');
  assert.match(content, /\.identity-container/, 'identity container class must exist');
  assert.match(content, /\.identity-metric-grid/, 'metric grid class must exist');
  assert.match(content, /\.status-pill\.active/, 'active status pill must exist');
  assert.match(content, /\.status-pill\.suspended/, 'suspended status pill must exist');
  assert.match(content, /\.status-pill\.revoked/, 'revoked status pill must exist');
  assert.match(content, /\.form-control/, 'form control styling must exist');
});

