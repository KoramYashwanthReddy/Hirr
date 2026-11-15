import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const catalogPath = path.resolve('src/main/resources/architecture/support-workload-availability-skills-catalog.json');
const apiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
const htmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
const scriptPath = path.resolve('frontend/app/admin/support-tickets/script.js');

test('Module 35 Architecture Catalog Governance', async (t) => {
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    await t.test('catalog specifies Module 35 metadata and invariants', () => {
        assert.equal(catalog.module, 'MODULE_35');
        assert.equal(catalog.phase, 'PHASE_7_AGENT_WORKSPACE_QUEUE_MANAGEMENT');
        assert.ok(Array.isArray(catalog.securityInvariants), 'Must have security invariants');
        assert.ok(catalog.securityInvariants.length >= 5, 'Must have at least 5 security invariants');
    });

    await t.test('supported availability states defined', () => {
        const states = catalog.summary?.supportedAvailabilityStates || [];
        assert.ok(Array.isArray(states), 'Must define supportedAvailabilityStates array');
        assert.ok(states.includes('AVAILABLE'));
        assert.ok(states.includes('BUSY'));
        assert.ok(states.includes('AWAY'));
        assert.ok(states.includes('OFFLINE'));
    });

    await t.test('skills catalogue contains enterprise competencies', () => {
        assert.ok(Array.isArray(catalog.skillsCatalogue), 'Must define skillsCatalogue array');
        assert.ok(catalog.skillsCatalogue.length >= 6, 'Must have at least 6 standard skills');
        const skillCodes = catalog.skillsCatalogue.map(s => s.skillCode);
        assert.ok(skillCodes.includes('SKILL-BILLING-PAYMENTS'));
        assert.ok(skillCodes.includes('SKILL-AUTH-SECURITY'));
        assert.ok(skillCodes.includes('SKILL-API-INTEGRATIONS'));
        assert.ok(skillCodes.includes('SKILL-DATABASE-PERF'));
        assert.ok(skillCodes.includes('SKILL-VIP-ENTERPRISE'));
        assert.ok(skillCodes.includes('SKILL-GENERAL-TRIAGE'));
    });

    await t.test('initial agent profiles defined with queues and skills', () => {
        assert.ok(Array.isArray(catalog.initialAgentProfiles), 'Must define initialAgentProfiles array');
        assert.ok(catalog.initialAgentProfiles.length >= 5, 'Must have at least 5 initial agent profiles');
        const sarah = catalog.initialAgentProfiles.find(a => a.userId === 101);
        assert.ok(sarah, 'Must have Sarah Agent (101)');
        assert.equal(sarah.status, 'AVAILABLE');
        assert.ok(sarah.assignedQueues.length > 0, 'Must have assigned queues');
        assert.ok(sarah.skills.length > 0, 'Must have skills');
    });
});

test('Module 35 Frontend API Client Governance', async (t) => {
    assert.ok(fs.existsSync(apiPath), 'API client file must exist');
    const apiCode = fs.readFileSync(apiPath, 'utf8');

    await t.test('exports agent availability API functions', () => {
        assert.match(apiCode, /export async function fetchMyAvailability\(/);
        assert.match(apiCode, /export async function updateMyAvailability\(/);
        assert.match(apiCode, /export async function fetchTeamAvailability\(/);
        assert.match(apiCode, /export async function updateAgentAvailability\(/);
        assert.match(apiCode, /export async function updateAgentCapacity\(/);
    });

    await t.test('exports skills management API functions', () => {
        assert.match(apiCode, /export async function fetchAvailableSkills\(/);
        assert.match(apiCode, /export async function fetchMySkills\(/);
        assert.match(apiCode, /export async function addMySkill\(/);
        assert.match(apiCode, /export async function fetchAgentSkills\(/);
        assert.match(apiCode, /export async function verifyAgentSkill\(/);
        assert.match(apiCode, /export async function removeAgentSkill\(/);
    });

    await t.test('exports workload and capacity-aware recommendation APIs', () => {
        assert.match(apiCode, /export async function fetchMyWorkload\(/);
        assert.match(apiCode, /export async function fetchTeamWorkload\(/);
        assert.match(apiCode, /export async function fetchAssignmentRecommendations\(/);
    });

    await t.test('targets canonical REST endpoints for workload service', () => {
        assert.match(apiCode, /\/api\/v1\/support/);
        assert.match(apiCode, /\/agent\/me\/availability/);
        assert.match(apiCode, /\/manager\/agents/);
        assert.match(apiCode, /\/assignment-recommendations/);
    });
});

test('Module 35 Frontend HTML DOM Governance', async (t) => {
    assert.ok(fs.existsSync(htmlPath), 'HTML file must exist');
    const htmlCode = fs.readFileSync(htmlPath, 'utf8');

    await t.test('contains agent availability header widget', () => {
        assert.match(htmlCode, /id="agent-workload-widget"/);
        assert.match(htmlCode, /id="agent-status-indicator"/);
        assert.match(htmlCode, /id="agent-status-select"/);
        assert.match(htmlCode, /id="agent-capacity-pill"/);
    });

    await t.test('contains team workload tab button and KPI card', () => {
        assert.match(htmlCode, /data-tab="team-workload"/);
        assert.match(htmlCode, /id="kpi-team-capacity"/);
    });

    await t.test('contains team workload and skills tab content panel', () => {
        assert.match(htmlCode, /id="tab-team-workload"/);
        assert.match(htmlCode, /id="wl-metric-total-agents"/);
        assert.match(htmlCode, /id="wl-metric-available-busy"/);
        assert.match(htmlCode, /id="wl-metric-active-tickets"/);
        assert.match(htmlCode, /id="wl-metric-utilization"/);
        assert.match(htmlCode, /id="table-agent-workloads"/);
        assert.match(htmlCode, /id="table-skills-catalogue"/);
        assert.match(htmlCode, /id="form-enroll-skill"/);
        assert.match(htmlCode, /id="my-skills-chips"/);
    });

    await t.test('contains recommendation helper in ticket transfer modal', () => {
        assert.match(htmlCode, /id="btn-get-transfer-recommendation"/);
        assert.match(htmlCode, /id="transfer-recommendation-box"/);
    });
});

test('Module 35 Frontend Script Logic Governance', async (t) => {
    assert.ok(fs.existsSync(scriptPath), 'Script file must exist');
    const scriptCode = fs.readFileSync(scriptPath, 'utf8');

    await t.test('wires workload and availability event handlers', () => {
        assert.match(scriptCode, /setupWorkloadAndAvailability/);
        assert.match(scriptCode, /loadTeamWorkloadAndSkills/);
    });

    await t.test('handles status indicator color changes', () => {
        assert.match(scriptCode, /function updateStatusDot/);
        assert.match(scriptCode, /#10b981/); // green for AVAILABLE
        assert.match(scriptCode, /#f59e0b/); // orange for BUSY
    });

    await t.test('handles recommendation fetching and application', () => {
        assert.match(scriptCode, /fetchAssignmentRecommendations/);
        assert.match(scriptCode, /Apply Recommendation/);
    });
});

