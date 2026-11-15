import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { resolve } from 'node:path';

const basePath = resolve(process.cwd(), 'frontend/app/admin/event-delivery');

test('Module 15: Reliable Event Delivery UI component files exist', () => {
  assert.ok(existsSync(resolve(basePath, 'api.js')), 'api.js must exist');
  assert.ok(existsSync(resolve(basePath, 'style.css')), 'style.css must exist');
  assert.ok(existsSync(resolve(basePath, 'index.html')), 'index.html must exist');
  assert.ok(existsSync(resolve(basePath, 'script.js')), 'script.js must exist');
});

test('Module 15: Reliable Event Delivery API exports all required endpoints', () => {
  const content = readFileSync(resolve(basePath, 'api.js'), 'utf-8');
  assert.match(content, /getSummary:\s*async/, 'getSummary method must be exported');
  assert.match(content, /getOutboxEvents:\s*async/, 'getOutboxEvents method must be exported');
  assert.match(content, /getOutboxEventById:\s*async/, 'getOutboxEventById method must be exported');
  assert.match(content, /getConsumerInboxRecords:\s*async/, 'getConsumerInboxRecords method must be exported');
  assert.match(content, /getDeliveryFailures:\s*async/, 'getDeliveryFailures method must be exported');
  assert.match(content, /retryOutboxEvent:\s*async/, 'retryOutboxEvent method must be exported');
});

test('Module 15: HTML template defines outbox tabs, metrics, and details drawer', () => {
  const content = readFileSync(resolve(basePath, 'index.html'), 'utf-8');
  assert.match(content, /data-tab="outbox"/, 'outbox tab must exist');
  assert.match(content, /data-tab="inbox"/, 'inbox tab must exist');
  assert.match(content, /data-tab="failures"/, 'failures tab must exist');
  assert.match(content, /data-tab="architecture"/, 'architecture tab must exist');
  assert.match(content, /id="delivery-drawer"/, 'Slide-in delivery drawer must be present');
  assert.match(content, /id="filter-outbox-search"/, 'Filter outbox search input must be present');
});

test('Module 15: Script implements filter logic, drawer controls, and retry handlers', () => {
  const content = readFileSync(resolve(basePath, 'script.js'), 'utf-8');
  assert.match(content, /export async function initReliableDeliveryCenter/, 'init function must be exported');
  assert.match(content, /setupTabs/, 'setupTabs must be implemented');
  assert.match(content, /setupFilters/, 'setupFilters must be implemented');
  assert.match(content, /setupDrawer/, 'setupDrawer must be implemented');
  assert.match(content, /openOutboxDetails/, 'openOutboxDetails must be implemented');
  assert.match(content, /handleRetry/, 'handleRetry must be implemented');
});

test('Module 15: Stylesheet provides modular styling for metrics, status pills, and code block', () => {
  const content = readFileSync(resolve(basePath, 'style.css'), 'utf-8');
  assert.match(content, /\.delivery-container/, 'delivery container class must exist');
  assert.match(content, /\.delivery-metric-grid/, 'metric grid class must exist');
  assert.match(content, /\.status-pill\.published/, 'published status pill must exist');
  assert.match(content, /\.status-pill\.processed/, 'processed status pill must exist');
  assert.match(content, /\.btn-retry/, 'btn-retry styling must exist');
});

