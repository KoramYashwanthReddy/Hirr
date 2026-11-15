import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { resolve } from 'node:path';

const basePath = resolve(process.cwd(), 'frontend/app/admin/event-governance');

test('Module 12: Event Governance component files exist', () => {
  assert.ok(existsSync(resolve(basePath, 'api.js')), 'api.js must exist');
  assert.ok(existsSync(resolve(basePath, 'style.css')), 'style.css must exist');
  assert.ok(existsSync(resolve(basePath, 'index.html')), 'index.html must exist');
  assert.ok(existsSync(resolve(basePath, 'script.js')), 'script.js must exist');
});

test('Module 12: Event Governance API exports all required endpoints', () => {
  const content = readFileSync(resolve(basePath, 'api.js'), 'utf-8');
  assert.match(content, /getSummary:\s*async/, 'getSummary method must be exported');
  assert.match(content, /getAllEvents:\s*async/, 'getAllEvents method must be exported');
  assert.match(content, /getEventByCode:\s*async/, 'getEventByCode method must be exported');
  assert.match(content, /validateEventGovernance:\s*async/, 'validateEventGovernance method must be exported');
  assert.match(content, /checkEventCompatibility:\s*async/, 'checkEventCompatibility method must be exported');
});

test('Module 12: HTML template defines 5 event governance tabs', () => {
  const content = readFileSync(resolve(basePath, 'index.html'), 'utf-8');
  assert.match(content, /data-tab="tab-event-overview"/, 'tab-event-overview must exist');
  assert.match(content, /data-tab="tab-event-registry"/, 'tab-event-registry must exist');
  assert.match(content, /data-tab="tab-envelope-spec"/, 'tab-envelope-spec must exist');
  assert.match(content, /data-tab="tab-event-compatibility"/, 'tab-event-compatibility must exist');
  assert.match(content, /data-tab="tab-event-validation"/, 'tab-event-validation must exist');
  assert.match(content, /id="event-drawer"/, 'Slide-in event drawer must be present');
});

test('Module 12: Script binds tab switching, filters, and compatibility check', () => {
  const content = readFileSync(resolve(basePath, 'script.js'), 'utf-8');
  assert.match(content, /export async function initEventGovernanceCenter/, 'init function must be exported');
  assert.match(content, /bindTabs/, 'bindTabs must be implemented');
  assert.match(content, /bindFilterEvents/, 'bindFilterEvents must be implemented');
  assert.match(content, /openEventDrawer/, 'openEventDrawer must be implemented');
  assert.match(content, /bindCompatibilityEvents/, 'bindCompatibilityEvents must be implemented');
});

test('Module 12: Stylesheet provides modular styling for metrics, tables, and drawers', () => {
  const content = readFileSync(resolve(basePath, 'style.css'), 'utf-8');
  assert.match(content, /\.events-container/, 'events container class must exist');
  assert.match(content, /\.events-metric-grid/, 'metric grid class must exist');
  assert.match(content, /\.badge-implemented/, 'implemented badge must exist');
  assert.match(content, /\.drawer-content/, 'drawer styling must exist');
});

