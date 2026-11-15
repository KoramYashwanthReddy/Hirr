import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const catalogPath = path.resolve('src/main/resources/architecture/support-agent-ownership-transfer-catalog.json');
const apiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
const htmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
const scriptPath = path.resolve('frontend/app/admin/support-tickets/script.js');

test('Module 33 Architecture Catalog Governance', async (t) => {
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    await t.test('catalog specifies Module 33 metadata and invariants', () => {
        assert.equal(catalog.module, 'MODULE_33');
        assert.equal(catalog.phase, 'PHASE_7_AGENT_WORKSPACE_QUEUE_MANAGEMENT');
        assert.ok(Array.isArray(catalog.securityInvariants), 'Must have security invariants');
        assert.ok(catalog.securityInvariants.length >= 5, 'Must have at least 5 security invariants');
    });

    await t.test('supported operations configured', () => {
        const ops = catalog.summary?.supportedOperations || catalog.operations || [];
        assert.ok(Array.isArray(ops), 'Must define operations array');
        assert.ok(ops.includes('ASSIGN'));
        assert.ok(ops.includes('REASSIGN'));
        assert.ok(ops.includes('UNASSIGN'));
        assert.ok(ops.includes('TRANSFER_SAME_QUEUE'));
        assert.ok(ops.includes('TRANSFER_CROSS_QUEUE'));
    });

    await t.test('standard eligible agents configured with tenant & queue scopes', () => {
        assert.ok(Array.isArray(catalog.standardEligibleAgents), 'Must define standardEligibleAgents array');
        assert.ok(catalog.standardEligibleAgents.length >= 5, 'Must define at least 5 eligible agents');

        const globalAgents = catalog.standardEligibleAgents.filter(a => a.companyScope === 'GLOBAL');
        assert.ok(globalAgents.length >= 2, 'Must have at least 2 global support agents');

        const tenantAgents = catalog.standardEligibleAgents.filter(a => a.companyScope !== 'GLOBAL');
        assert.ok(tenantAgents.length >= 1, 'Must have at least 1 tenant-specific dedicated agent');
    });
});

test('Module 33 Frontend API Client Governance', async (t) => {
    assert.ok(fs.existsSync(apiPath), 'API client file must exist');
    const apiCode = fs.readFileSync(apiPath, 'utf8');

    await t.test('exports agent ownership, unassignment, and transfer API functions', () => {
        assert.match(apiCode, /export async function fetchCurrentAssignment\(/);
        assert.match(apiCode, /export async function assignTicketAgent\(/);
        assert.match(apiCode, /export async function unassignTicketAgent\(/);
        assert.match(apiCode, /export async function transferTicketAgent\(/);
        assert.match(apiCode, /export async function fetchOwnershipHistory\(/);
        assert.match(apiCode, /export async function fetchEligibleAgents\(/);
    });

    await t.test('targets canonical REST endpoints for ownership and transfer', () => {
        assert.match(apiCode, /const ASSIGNMENT_BASE_URL = '\/api\/v1\/support\/tickets';/);
        assert.match(apiCode, /\$\{ASSIGNMENT_BASE_URL\}\/\$\{encodeURIComponent\(ticketReference\)\}\/assignment/);
        assert.match(apiCode, /\$\{ASSIGNMENT_BASE_URL\}\/\$\{encodeURIComponent\(ticketReference\)\}\/transfer/);
        assert.match(apiCode, /\$\{ASSIGNMENT_BASE_URL\}\/\$\{encodeURIComponent\(ticketReference\)\}\/ownership-history/);
        assert.match(apiCode, /\/api\/v1\/support\/agents\/eligible/);
    });
});

test('Module 33 Frontend DOM and UI View Governance', async (t) => {
    assert.ok(fs.existsSync(htmlPath), 'Index HTML file must exist');
    const htmlCode = fs.readFileSync(htmlPath, 'utf8');

    await t.test('includes Assignee column in Agent Workspace inbox table', () => {
        assert.match(htmlCode, /<th>Assignee<\/th>/);
        assert.match(htmlCode, /id="table-agent-tickets"/);
    });

    await t.test('includes Assign / Reassign and Transfer buttons in Ticket Inspection Drawer', () => {
        assert.match(htmlCode, /id="btn-open-assign-modal"/);
        assert.match(htmlCode, /id="btn-open-transfer-modal"/);
        assert.match(htmlCode, /id="detail-ticket-assignee"/);
    });

    await t.test('includes Assign / Reassign modal structure with unassign capability', () => {
        assert.match(htmlCode, /id="modal-ticket-assign"/);
        assert.match(htmlCode, /id="form-ticket-assign"/);
        assert.match(htmlCode, /id="select-assign-agent"/);
        assert.match(htmlCode, /id="input-assign-reason"/);
        assert.match(htmlCode, /id="btn-submit-unassign"/);
    });

    await t.test('includes Transfer modal structure with cross-queue and handoff notes', () => {
        assert.match(htmlCode, /id="modal-ticket-transfer"/);
        assert.match(htmlCode, /id="form-ticket-transfer"/);
        assert.match(htmlCode, /id="select-transfer-queue"/);
        assert.match(htmlCode, /id="select-transfer-agent"/);
        assert.match(htmlCode, /id="input-transfer-reason"/);
        assert.match(htmlCode, /id="input-transfer-handoff"/);
    });
});

test('Module 33 Frontend Script Logic Integration Governance', async (t) => {
    assert.ok(fs.existsSync(scriptPath), 'Script file must exist');
    const scriptCode = fs.readFileSync(scriptPath, 'utf8');

    await t.test('imports Module 33 API functions', () => {
        assert.match(scriptCode, /fetchCurrentAssignment/);
        assert.match(scriptCode, /assignTicketAgent/);
        assert.match(scriptCode, /unassignTicketAgent/);
        assert.match(scriptCode, /transferTicketAgent/);
        assert.match(scriptCode, /fetchOwnershipHistory/);
        assert.match(scriptCode, /fetchEligibleAgents/);
    });

    await t.test('initializes and wires setupAssignmentAndTransferEvents', () => {
        assert.match(scriptCode, /setupAssignmentAndTransferEvents\(\)/);
        assert.match(scriptCode, /function setupAssignmentAndTransferEvents\(\)/);
    });

    await t.test('renders assigned agent in agent inbox table rows', () => {
        assert.match(scriptCode, /ticket\.assignedAgentName/);
        assert.match(scriptCode, /Unassigned/);
    });
});
