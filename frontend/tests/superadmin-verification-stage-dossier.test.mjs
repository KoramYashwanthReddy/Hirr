import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const htmlPath = path.resolve('frontend/app/superadmin/verification/index.html');
const jsPath = path.resolve('frontend/app/superadmin/verification/script.js');
const cssPath = path.resolve('frontend/app/superadmin/verification/style.css');

test('Super Admin Verification Center - Dual-Sided Telemetry & Sequential Stage Workspaces', async (t) => {
    const html = fs.readFileSync(htmlPath, 'utf-8');
    const js = fs.readFileSync(jsPath, 'utf-8');
    const css = fs.readFileSync(cssPath, 'utf-8');

    await t.test('1. Overview Tab contains Dual-Sided Activity Telemetry Streams', () => {
        assert.ok(html.includes('id="detail-tab-overview"'), 'Overview tab panel must exist');
        assert.ok(html.includes('id="detail-stream-applicant"'), 'Applicant activity stream must exist in overview');
        assert.ok(html.includes('id="detail-stream-governance"'), 'Platform governance activity stream must exist in overview');
        assert.ok(html.includes('Applicant &amp; Corporate Submissions') || html.includes('Applicant & Corporate Submissions'), 'Applicant column header must exist');
        assert.ok(html.includes('Platform Governance &amp; Clearance') || html.includes('Platform Governance & Clearance'), 'Governance column header must exist');
        assert.ok(!html.includes('id="detail-stage-review-matrix"'), 'Redundant stage matrix in overview must be removed');
    });

    await t.test('2. Sequential Stage Tabs (Stages 1 through 6) exist in Navigation & DOM', () => {
        // Tab navigation items
        assert.ok(html.includes("switchDetailTab(this, 'overview')"), 'Overview nav button exists');
        assert.ok(html.includes("switchDetailTab(this, 'stage1')"), 'Stage 1 nav button exists');
        assert.ok(html.includes("switchDetailTab(this, 'stage2')"), 'Stage 2 nav button exists');
        assert.ok(html.includes("switchDetailTab(this, 'stage3')"), 'Stage 3 nav button exists');
        assert.ok(html.includes("switchDetailTab(this, 'stage4')"), 'Stage 4 nav button exists');
        assert.ok(html.includes("switchDetailTab(this, 'stage5')"), 'Stage 5 nav button exists');
        assert.ok(html.includes("switchDetailTab(this, 'stage6')"), 'Stage 6 nav button exists');
        assert.ok(html.includes("switchDetailTab(this, 'dossier')"), 'Complete Info nav button exists');

        // Stage Panels
        assert.ok(html.includes('id="detail-tab-stage1"'), 'Stage 1 panel must exist');
        assert.ok(html.includes('id="detail-tab-stage2"'), 'Stage 2 panel must exist');
        assert.ok(html.includes('id="detail-tab-stage3"'), 'Stage 3 panel must exist');
        assert.ok(html.includes('id="detail-tab-stage4"'), 'Stage 4 panel must exist');
        assert.ok(html.includes('id="detail-tab-stage5"'), 'Stage 5 panel must exist');
        assert.ok(html.includes('id="detail-tab-stage6"'), 'Stage 6 panel must exist');
        assert.ok(html.includes('id="detail-tab-dossier"'), 'Complete Dossier panel must exist');
    });

    await t.test('3. Each Stage Tab includes Data Grid, Verification Evidence & Stage Clearance Decision Box', () => {
        // Stage 1
        assert.ok(html.includes('id="stage1-legal-name"'), 'Stage 1 legal name field exists');
        assert.ok(html.includes('id="stage1-domain"'), 'Stage 1 domain field exists');
        assert.ok(html.includes('id="stage1-approve-btn"'), 'Stage 1 approve button exists');

        // Stage 2
        assert.ok(html.includes('id="stage2-cin"'), 'Stage 2 CIN field exists');
        assert.ok(html.includes('id="stage2-docs-table-body"'), 'Stage 2 document table exists');
        assert.ok(html.includes('id="stage2-approve-btn"'), 'Stage 2 approve button exists');

        // Stage 3
        assert.ok(html.includes('id="stage3-tax-id"'), 'Stage 3 Tax ID field exists');
        assert.ok(html.includes('id="stage3-docs-table-body"'), 'Stage 3 document table exists');
        assert.ok(html.includes('id="stage3-approve-btn"'), 'Stage 3 approve button exists');

        // Stage 4
        assert.ok(html.includes('id="stage4-admin-name"'), 'Stage 4 admin name field exists');
        assert.ok(html.includes('id="stage4-admin-email"'), 'Stage 4 admin email field exists');
        assert.ok(html.includes('id="stage4-docs-table-body"'), 'Stage 4 document table exists');
        assert.ok(html.includes('id="stage4-approve-btn"'), 'Stage 4 approve button exists');

        // Stage 5
        assert.ok(html.includes('id="stage5-address"'), 'Stage 5 physical address field exists');
        assert.ok(html.includes('id="stage5-docs-table-body"'), 'Stage 5 document table exists');
        assert.ok(html.includes('id="stage5-approve-btn"'), 'Stage 5 approve button exists');

        // Stage 6
        assert.ok(html.includes('id="stage6-summary-matrix"'), 'Stage 6 readiness audit matrix exists');
        assert.ok(html.includes('id="stage6-license-key"'), 'Stage 6 license key preview exists');
        assert.ok(html.includes('id="stage6-license-grant-btn"'), 'Stage 6 commercial license grant button exists');
    });

    await t.test('4. Complete Info Dossier contains all 6 Unified Sections', () => {
        assert.ok(html.includes('id="dossier-title"'), 'Dossier title exists');
        assert.ok(html.includes('id="dossier-case-meta"'), 'Dossier case meta exists');
        assert.ok(html.includes('id="dossier-docs-table-body"'), 'Dossier full documents table exists');
        assert.ok(html.includes('id="dossier-stages-table-body"'), 'Dossier full stages table exists');
        assert.ok(html.includes('id="dossier-audit-table-body"'), 'Dossier cryptographic audit table exists');
        assert.ok(html.includes('downloadFullDossierJson()'), 'Dossier export JSON handler wired');
    });

    await t.test('5. JavaScript Logic & Event Handlers are strictly validated', () => {
        assert.ok(js.includes('function switchDetailTab'), 'switchDetailTab function must exist');
        assert.ok(js.includes('detail-stream-applicant'), 'Script populates applicant stream');
        assert.ok(js.includes('detail-stream-governance'), 'Script populates governance stream');
        assert.ok(js.includes('function approveStageFromTab'), 'approveStageFromTab function must exist');
        assert.ok(js.includes('function requestChangesForStage'), 'requestChangesForStage function must exist');
        assert.ok(js.includes('function downloadFullDossierJson'), 'downloadFullDossierJson function must exist');
    });

    await t.test('6. CSS Classes for Dual Stream & Stage Workspaces exist', () => {
        assert.ok(css.includes('.sa-dual-activity-grid'), 'sa-dual-activity-grid class exists');
        assert.ok(css.includes('.sa-activity-stream'), 'sa-activity-stream class exists');
        assert.ok(css.includes('.sa-stage-hero-banner'), 'sa-stage-hero-banner class exists');
        assert.ok(css.includes('.sa-stage-decision-box'), 'sa-stage-decision-box class exists');
        assert.ok(css.includes('.sa-dossier-card'), 'sa-dossier-card class exists');
    });
});
