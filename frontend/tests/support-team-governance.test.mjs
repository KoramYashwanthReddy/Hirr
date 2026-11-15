import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 18: Support Team Membership, Organizational Scope & Agent Access Management', () => {

  it('Suite 1: UI DOM Structure and Component Verification', () => {
    const htmlPath = path.resolve('frontend/app/admin/team-governance/index.html');
    assert.strictEqual(fs.existsSync(htmlPath), true, 'index.html must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.strictEqual(html.includes('team-gov-container'), true, 'Must include team-gov-container');
    assert.strictEqual(html.includes('kpi-total-teams'), true, 'Must include total teams KPI');
    assert.strictEqual(html.includes('kpi-active-teams'), true, 'Must include active teams KPI');
    assert.strictEqual(html.includes('kpi-total-memberships'), true, 'Must include total memberships KPI');
    assert.strictEqual(html.includes('kpi-active-memberships'), true, 'Must include active memberships KPI');

    // Verify tabs
    assert.strictEqual(html.includes('data-tab="tab-teams"'), true, 'Must include teams tab');
    assert.strictEqual(html.includes('data-tab="tab-roster"'), true, 'Must include roster tab');
    assert.strictEqual(html.includes('data-tab="tab-scopes"'), true, 'Must include scopes tab');
    assert.strictEqual(html.includes('data-tab="tab-audit"'), true, 'Must include audit tab');

    // Verify Drawer and Modal
    assert.strictEqual(html.includes('id="team-drawer"'), true, 'Must include team detail drawer');
    assert.strictEqual(html.includes('id="create-team-modal"'), true, 'Must include create team modal');
    assert.strictEqual(html.includes('id="add-member-panel"'), true, 'Must include add member panel');
  });

  it('Suite 2: API Client and Catalog Fallback Governance', () => {
    const apiPath = path.resolve('frontend/app/admin/team-governance/api.js');
    assert.strictEqual(fs.existsSync(apiPath), true, 'api.js must exist');

    const apiCode = fs.readFileSync(apiPath, 'utf8');
    assert.strictEqual(apiCode.includes('TeamGovernanceAPI'), true, 'Must export TeamGovernanceAPI');
    assert.strictEqual(apiCode.includes('getSummary'), true, 'Must define getSummary');
    assert.strictEqual(apiCode.includes('getTeams'), true, 'Must define getTeams');
    assert.strictEqual(apiCode.includes('getTeamById'), true, 'Must define getTeamById');
    assert.strictEqual(apiCode.includes('createTeam'), true, 'Must define createTeam');
    assert.strictEqual(apiCode.includes('updateTeamStatus'), true, 'Must define updateTeamStatus');
    assert.strictEqual(apiCode.includes('getTeamMembers'), true, 'Must define getTeamMembers');
    assert.strictEqual(apiCode.includes('addTeamMember'), true, 'Must define addTeamMember');
    assert.strictEqual(apiCode.includes('updateMemberStatus'), true, 'Must define updateMemberStatus');
    assert.strictEqual(apiCode.includes('support-team-catalog.json'), true, 'Must include fallback to support-team-catalog.json');
  });

  it('Suite 3: Catalog Team and Membership Parity Verification', () => {
    const jsonPath = path.resolve('src/main/resources/architecture/support-team-catalog.json');
    assert.strictEqual(fs.existsSync(jsonPath), true, 'team catalog JSON must exist');

    const catalog = JSON.parse(fs.readFileSync(jsonPath, 'utf8'));
    assert.strictEqual(catalog.module, '18', 'Module must be 18');
    assert.strictEqual(catalog.summary.totalTeams, 5, 'Must have 5 teams in summary');
    assert.strictEqual(catalog.summary.totalMemberships, 5, 'Must have 5 memberships in summary');
    assert.strictEqual(Array.isArray(catalog.teams), true, 'teams must be an array');
    assert.strictEqual(catalog.teams.length, 5, 'Must declare exactly 5 baseline teams');

    const tier1 = catalog.teams.find(t => t.teamId === 'STM-GLOBAL-TIER1');
    assert.ok(tier1, 'STM-GLOBAL-TIER1 team must be present');
    assert.strictEqual(tier1.scopeType, 'GLOBAL', 'Tier 1 must be GLOBAL scope');

    const acmeDedicated = catalog.teams.find(t => t.teamId === 'STM-ACME-DEDICATED');
    assert.ok(acmeDedicated, 'STM-ACME-DEDICATED must be present');
    assert.strictEqual(acmeDedicated.scopeType, 'COMPANY', 'Acme team must be COMPANY scope');
    assert.strictEqual(acmeDedicated.scopeId, 'COMP-ACME-CORP', 'Acme scopeId must match company ID');
  });

  it('Suite 4: Admin Portal Navigation Integration', () => {
    const adminHtmlPath = path.resolve('frontend/app/admin/index.html');
    const adminHtml = fs.readFileSync(adminHtmlPath, 'utf8');

    assert.strictEqual(adminHtml.includes('id="nav-team-governance"'), true, 'Must have nav link in admin index.html');
    assert.strictEqual(adminHtml.includes('id="view-team-governance"'), true, 'Must have view container in admin index.html');
    assert.strictEqual(adminHtml.includes('team-governance/style.css'), true, 'Must link stylesheet in admin index.html');

    const adminScriptPath = path.resolve('frontend/app/admin/script.js');
    const adminScript = fs.readFileSync(adminScriptPath, 'utf8');
    assert.strictEqual(adminScript.includes('ensureTeamGovernanceViewLoaded'), true, 'Must define view loader in admin script.js');
  });

  it('Suite 5: Security Architecture & Canonical Identity Invariant Checks', () => {
    const sqlPath = path.resolve('src/main/resources/db/manual/V234_1__support_team_membership_and_organizational_scope.sql');
    assert.strictEqual(fs.existsSync(sqlPath), true, 'V234_1 migration SQL must exist');

    const sql = fs.readFileSync(sqlPath, 'utf8');
    assert.strictEqual(sql.includes('support_teams'), true, 'Must create support_teams table');
    assert.strictEqual(sql.includes('support_team_memberships'), true, 'Must create support_team_memberships table');
    assert.strictEqual(sql.includes('support_team_audit_log'), true, 'Must create support_team_audit_log table');
    assert.strictEqual(sql.includes('uk_support_team_member UNIQUE (team_id, user_id)'), true, 'Must enforce unique constraint on team-user membership');
    assert.strictEqual(sql.includes('manager_user_id BIGINT REFERENCES users(id)'), true, 'Must reference canonical users table for managers');
    assert.strictEqual(sql.includes('user_id BIGINT NOT NULL REFERENCES users(id)'), true, 'Must reference canonical users table for members');
  });

});

