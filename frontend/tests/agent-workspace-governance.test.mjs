import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend');

describe('Module 31: Support Agent Workspace & Unified Ticket Inbox Governance', () => {

    it('should have architectural catalog with correct views and sort allowlist', () => {
        const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/agent-workspace-catalog.json');
        assert.ok(fs.existsSync(catalogPath), 'agent-workspace-catalog.json must exist');

        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.equal(catalog.module, 'MODULE_31');
        assert.ok(catalog.inboxViews.length >= 6, 'Must define at least 6 standard inbox views');
        
        const viewCodes = catalog.inboxViews.map(v => v.code);
        assert.ok(viewCodes.includes('ALL'), 'Must include ALL view');
        assert.ok(viewCodes.includes('OPEN'), 'Must include OPEN view');
        assert.ok(viewCodes.includes('IN_PROGRESS'), 'Must include IN_PROGRESS view');
        assert.ok(viewCodes.includes('WAITING'), 'Must include WAITING view');
        assert.ok(viewCodes.includes('RESOLVED'), 'Must include RESOLVED view');
        assert.ok(viewCodes.includes('CLOSED'), 'Must include CLOSED view');

        assert.ok(catalog.summary.supportedSortFields.includes('updatedAt'), 'Must support updatedAt sort');
        assert.ok(catalog.summary.supportedSortFields.includes('priority'), 'Must support priority sort');
        assert.ok(catalog.summary.supportedSortFields.includes('severity'), 'Must support severity sort');
    });

    it('should have database migration V244_1 and schema parity for index optimizations', () => {
        const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V244_1__support_agent_workspace_and_unified_ticket_inbox.sql');
        assert.ok(fs.existsSync(migrationPath), 'V244_1 migration must exist');

        const migrationSql = fs.readFileSync(migrationPath, 'utf8');
        assert.ok(migrationSql.includes('idx_st_status_updated'), 'Must define status_updated index');
        assert.ok(migrationSql.includes('idx_st_company_status'), 'Must define company_status index');

        const schemaPath = path.join(projectRoot, 'src/main/resources/db/schema.sql');
        const schemaSql = fs.readFileSync(schemaPath, 'utf8');
        assert.ok(schemaSql.includes('idx_st_status_updated'), 'schema.sql must contain matching index');
    });

    it('should export all required agent inbox methods from frontend api.js', () => {
        const apiPath = path.join(projectRoot, 'frontend/app/admin/support-tickets/api.js');
        const apiContent = fs.readFileSync(apiPath, 'utf8');

        assert.ok(apiContent.includes('export async function fetchAgentInbox'), 'Must export fetchAgentInbox');
        assert.ok(apiContent.includes('export async function fetchAgentInboxCounts'), 'Must export fetchAgentInboxCounts');
        assert.ok(apiContent.includes('export async function fetchAgentTicketDetail'), 'Must export fetchAgentTicketDetail');
        assert.ok(apiContent.includes('export async function fetchAgentTicketHistory'), 'Must export fetchAgentTicketHistory');
        assert.ok(apiContent.includes('export async function loadAgentWorkspaceCatalog'), 'Must export loadAgentWorkspaceCatalog');
    });

    it('should have required HTML UI elements in support-tickets index.html', () => {
        const htmlPath = path.join(projectRoot, 'frontend/app/admin/support-tickets/index.html');
        const html = fs.readFileSync(htmlPath, 'utf8');

        assert.ok(html.includes('id="tab-agent-console"'), 'Must have agent-console tab container');
        assert.ok(html.includes('id="agent-inbox-view-tabs"'), 'Must have quick view tabs container');
        assert.ok(html.includes('id="filter-agent-query"'), 'Must have query search input');
        assert.ok(html.includes('id="filter-agent-status"'), 'Must have status filter select');
        assert.ok(html.includes('id="filter-agent-priority"'), 'Must have priority filter select');
        assert.ok(html.includes('id="filter-agent-severity"'), 'Must have severity filter select');
        assert.ok(html.includes('id="filter-agent-sort-by"'), 'Must have sort by select');
        assert.ok(html.includes('id="filter-agent-sort-dir"'), 'Must have sort direction select');
        assert.ok(html.includes('id="table-agent-tickets"'), 'Must have agent tickets table');
        assert.ok(html.includes('id="agent-pagination-start"'), 'Must have pagination indicators');
        assert.ok(html.includes('id="drawer-agent-ticket-detail"'), 'Must have ticket detail drawer');
        assert.ok(html.includes('id="container-ticket-timeline-drawer"'), 'Must have timeline container inside detail drawer');
    });

    it('should wire script.js with unified inbox logic and event listeners', () => {
        const scriptPath = path.join(projectRoot, 'frontend/app/admin/support-tickets/script.js');
        const script = fs.readFileSync(scriptPath, 'utf8');

        assert.ok(script.includes('setupAgentWorkspace'), 'Must setup agent workspace');
        assert.ok(script.includes('loadAgentCounts'), 'Must load agent counts');
        assert.ok(script.includes('openAgentTicketDetail'), 'Must provide openAgentTicketDetail handler');
        assert.ok(script.includes('updateAgentPaginationControls'), 'Must provide updateAgentPaginationControls');
    });
});
