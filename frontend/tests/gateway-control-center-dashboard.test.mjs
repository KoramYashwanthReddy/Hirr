import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { resolve } from 'node:path';

const basePath = resolve(process.cwd(), 'frontend/app/admin/gateway-control-center');

test('Module 9: Gateway Control Center component files exist', () => {
  assert.ok(existsSync(resolve(basePath, 'api.js')), 'api.js must exist');
  assert.ok(existsSync(resolve(basePath, 'style.css')), 'style.css must exist');
  assert.ok(existsSync(resolve(basePath, 'index.html')), 'index.html must exist');
  assert.ok(existsSync(resolve(basePath, 'script.js')), 'script.js must exist');
});

test('Module 9: Gateway Control Center API exports all required endpoints', () => {
  const content = readFileSync(resolve(basePath, 'api.js'), 'utf-8');
  assert.match(content, /getSummary:\s*async/, 'getSummary method must be exported');
  assert.match(content, /getAllRoutes:\s*async/, 'getAllRoutes method must be exported');
  assert.match(content, /getRouteById:\s*async/, 'getRouteById method must be exported');
  assert.match(content, /getRateLimitingPolicies:\s*async/, 'getRateLimitingPolicies method must be exported');
  assert.match(content, /getHttpSecurityPolicy:\s*async/, 'getHttpSecurityPolicy method must be exported');
  assert.match(content, /validateGatewayGovernance:\s*async/, 'validateGatewayGovernance method must be exported');
});

test('Module 9: HTML template defines 5 essential governance tabs', () => {
  const content = readFileSync(resolve(basePath, 'index.html'), 'utf-8');
  assert.match(content, /data-tab="tab-overview"/, 'tab-overview must exist');
  assert.match(content, /data-tab="tab-routes"/, 'tab-routes must exist');
  assert.match(content, /data-tab="tab-rate-limits"/, 'tab-rate-limits must exist');
  assert.match(content, /data-tab="tab-security"/, 'tab-security must exist');
  assert.match(content, /data-tab="tab-validation"/, 'tab-validation must exist');
  assert.match(content, /id="gateway-route-drawer"/, 'Slide-in drawer must be present');
});

test('Module 9: Script binds filters, drawer, and tab switching logic', () => {
  const content = readFileSync(resolve(basePath, 'script.js'), 'utf-8');
  assert.match(content, /export async function initGatewayControlCenter/, 'init function must be exported');
  assert.match(content, /bindTabs/, 'bindTabs must be implemented');
  assert.match(content, /bindFilterEvents/, 'bindFilterEvents must be implemented');
  assert.match(content, /openRouteDrawer/, 'openRouteDrawer must be implemented');
  assert.match(content, /renderHttpSecurityPolicies/, 'renderHttpSecurityPolicies must be implemented');
});

test('Module 9: Stylesheet provides modular styling for metrics, badges, and drawers', () => {
  const content = readFileSync(resolve(basePath, 'style.css'), 'utf-8');
  assert.match(content, /\.gateway-dashboard-container/, 'gateway container class must exist');
  assert.match(content, /\.gateway-metric-grid/, 'metric grid class must exist');
  assert.match(content, /\.badge-proxy/, 'proxy badge must exist');
  assert.match(content, /\.drawer-content/, 'drawer styling must exist');
});

