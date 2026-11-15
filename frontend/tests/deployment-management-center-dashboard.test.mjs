import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { resolve } from 'node:path';

const basePath = resolve(process.cwd(), 'frontend/app/admin/deployment-center');

test('Module 10: Deployment Center component files exist', () => {
  assert.ok(existsSync(resolve(basePath, 'api.js')), 'api.js must exist');
  assert.ok(existsSync(resolve(basePath, 'style.css')), 'style.css must exist');
  assert.ok(existsSync(resolve(basePath, 'index.html')), 'index.html must exist');
  assert.ok(existsSync(resolve(basePath, 'script.js')), 'script.js must exist');
});

test('Module 10: Deployment Center API exports all required endpoints', () => {
  const content = readFileSync(resolve(basePath, 'api.js'), 'utf-8');
  assert.match(content, /getSummary:\s*async/, 'getSummary method must be exported');
  assert.match(content, /getAllDeployableUnits:\s*async/, 'getAllDeployableUnits method must be exported');
  assert.match(content, /getDeployableUnitById:\s*async/, 'getDeployableUnitById method must be exported');
  assert.match(content, /getInfrastructureDependencies:\s*async/, 'getInfrastructureDependencies method must be exported');
  assert.match(content, /getEnvironments:\s*async/, 'getEnvironments method must be exported');
  assert.match(content, /validateDeploymentConfiguration:\s*async/, 'validateDeploymentConfiguration method must be exported');
});

test('Module 10: HTML template defines 5 essential deployment tabs', () => {
  const content = readFileSync(resolve(basePath, 'index.html'), 'utf-8');
  assert.match(content, /data-tab="tab-deploy-overview"/, 'tab-deploy-overview must exist');
  assert.match(content, /data-tab="tab-deploy-units"/, 'tab-deploy-units must exist');
  assert.match(content, /data-tab="tab-deploy-infra"/, 'tab-deploy-infra must exist');
  assert.match(content, /data-tab="tab-deploy-envs"/, 'tab-deploy-envs must exist');
  assert.match(content, /data-tab="tab-deploy-validation"/, 'tab-deploy-validation must exist');
  assert.match(content, /id="deploy-drawer"/, 'Slide-in unit drawer must be present');
});

test('Module 10: Script binds tab switching, unit drawers, and renders infrastructure', () => {
  const content = readFileSync(resolve(basePath, 'script.js'), 'utf-8');
  assert.match(content, /export async function initDeploymentCenter/, 'init function must be exported');
  assert.match(content, /bindTabs/, 'bindTabs must be implemented');
  assert.match(content, /renderUnitsTable/, 'renderUnitsTable must be implemented');
  assert.match(content, /openUnitDrawer/, 'openUnitDrawer must be implemented');
  assert.match(content, /renderInfraTable/, 'renderInfraTable must be implemented');
});

test('Module 10: Stylesheet provides modular styling for metrics, tables, and drawers', () => {
  const content = readFileSync(resolve(basePath, 'style.css'), 'utf-8');
  assert.match(content, /\.deployment-container/, 'deployment container class must exist');
  assert.match(content, /\.deployment-metric-grid/, 'metric grid class must exist');
  assert.match(content, /\.badge-ready/, 'ready badge must exist');
  assert.match(content, /\.drawer-content/, 'drawer styling must exist');
});

