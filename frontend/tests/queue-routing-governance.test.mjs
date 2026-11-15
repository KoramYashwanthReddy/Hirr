import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const catalogPath = path.resolve('src/main/resources/architecture/support-queue-routing-catalog.json');
const apiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
const htmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
const scriptPath = path.resolve('frontend/app/admin/support-tickets/script.js');

test('Module 32 Architecture Catalog Governance', async (t) => {
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    await t.test('catalog specifies Module 32 metadata and invariants', () => {
        assert.equal(catalog.module, 'MODULE_32');
        assert.equal(catalog.phase, 'PHASE_7_AGENT_WORKSPACE_QUEUE_MANAGEMENT');
        assert.ok(Array.isArray(catalog.securityInvariants), 'Must have security invariants');
        assert.ok(catalog.securityInvariants.length >= 5, 'Must have at least 5 security invariants');
    });

    await t.test('standard queues and fallback default queue configured', () => {
        assert.ok(Array.isArray(catalog.queues), 'Must define queues array');
        assert.ok(catalog.queues.length >= 6, 'Must define at least 6 standard queues');

        const defaultQueue = catalog.queues.find(q => q.isDefault === true);
        assert.ok(defaultQueue, 'Must designate a default fallback queue');
        assert.equal(defaultQueue.queueId, 'QUEUE-GENERAL-INTAKE');
        assert.equal(defaultQueue.scopeType, 'GLOBAL');
    });

    await t.test('deterministic routing rules with priority ordering configured', () => {
        assert.ok(Array.isArray(catalog.routingRules), 'Must define routingRules array');
        assert.ok(catalog.routingRules.length >= 7, 'Must define at least 7 routing rules');

        for (let i = 0; i < catalog.routingRules.length - 1; i++) {
            assert.ok(
                catalog.routingRules[i].evaluationPriority <= catalog.routingRules[i + 1].evaluationPriority,
                'Routing rules must be sorted in strictly ascending priority order'
            );
        }
    });
});

test('Module 32 Frontend API Client Governance', async (t) => {
    assert.ok(fs.existsSync(apiPath), 'API client file must exist');
    const apiCode = fs.readFileSync(apiPath, 'utf8');

    await t.test('exports queue management and manual rerouting API functions', () => {
        assert.match(apiCode, /export async function fetchQueues\(/);
        assert.match(apiCode, /export async function fetchQueueById\(/);
        assert.match(apiCode, /export async function createQueue\(/);
        assert.match(apiCode, /export async function updateQueue\(/);
        assert.match(apiCode, /export async function disableQueue\(/);
        assert.match(apiCode, /export async function fetchRoutingRules\(/);
        assert.match(apiCode, /export async function manualRerouteTicket\(/);
        assert.match(apiCode, /export async function fetchTicketRoutingHistory\(/);
    });

    await t.test('targets canonical REST endpoints for queues and routing', () => {
        assert.match(apiCode, /\/api\/v1\/support\/queues/);
        assert.match(apiCode, /\/api\/v1\/support\/routing-rules/);
        assert.match(apiCode, /\/api\/v1\/support\/tickets\/.*\/reroute/);
        assert.match(apiCode, /\/api\/v1\/support\/tickets\/.*\/routing-history/);
    });
});

test('Module 32 Frontend DOM and UI View Governance', async (t) => {
    assert.ok(fs.existsSync(htmlPath), 'Index HTML file must exist');
    const htmlCode = fs.readFileSync(htmlPath, 'utf8');

    await t.test('includes Queues & Routing tab and navigation button', () => {
        assert.match(htmlCode, /data-tab="queues-routing"/);
        assert.match(htmlCode, /id="tab-queues-routing"/);
        assert.match(htmlCode, /id="table-support-queues"/);
        assert.match(htmlCode, /id="table-routing-rules"/);
    });

    await t.test('includes queue filter dropdown in Agent Workspace toolbar', () => {
        assert.match(htmlCode, /id="filter-agent-queue"/);
        assert.match(htmlCode, /QUEUE-GENERAL-INTAKE/);
        assert.match(htmlCode, /QUEUE-TECHNICAL-ESCALATIONS/);
        assert.match(htmlCode, /QUEUE-BILLING-FINANCE/);
        assert.match(htmlCode, /UNQUEUED/);
    });

    await t.test('includes queue column and badge in agent inbox and drawer', () => {
        assert.match(htmlCode, /<th>Assigned Queue<\/th>/);
        assert.match(htmlCode, /id="detail-ticket-queue"/);
        assert.match(htmlCode, /id="btn-open-reroute-modal"/);
        assert.match(htmlCode, /id="modal-ticket-reroute"/);
    });
});

test('Module 32 Frontend Script Logic Governance', async (t) => {
    assert.ok(fs.existsSync(scriptPath), 'Script file must exist');
    const scriptCode = fs.readFileSync(scriptPath, 'utf8');

    await t.test('implements support queues loading and reroute event handling', () => {
        assert.match(scriptCode, /loadSupportQueuesTab/);
        assert.match(scriptCode, /setupQueueAndRoutingEvents/);
        assert.match(scriptCode, /manualRerouteTicket/);
        assert.match(scriptCode, /filter-agent-queue/);
    });
});

