import { test, describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

describe('Module 30: Customer Support Preferences, Feedback & Satisfaction Experience Governance Tests', () => {

    it('Architectural catalog customer-support-feedback-catalog.json exists and defines required policies', () => {
        const catalogPath = path.join(projectRoot, 'src', 'main', 'resources', 'architecture', 'customer-support-feedback-catalog.json');
        assert.ok(fs.existsSync(catalogPath), `Catalog not found at ${catalogPath}`);

        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.strictEqual(catalog.module, 'MODULE_30');
        assert.strictEqual(catalog.phase, 'PHASE_6_CUSTOMER_SUPPORT_EXPERIENCE');
        assert.strictEqual(catalog.summary.ratingScaleMin, 1);
        assert.strictEqual(catalog.summary.ratingScaleMax, 5);
        assert.strictEqual(catalog.summary.totalSatisfactionLevels, 5);
        assert.strictEqual(catalog.summary.totalFeedbackCategories, 5);
        assert.strictEqual(catalog.summary.totalCommunicationChannels, 2);

        assert.ok(Array.isArray(catalog.satisfactionLevels), 'Must define satisfactionLevels');
        assert.strictEqual(catalog.satisfactionLevels.length, 5);

        assert.ok(Array.isArray(catalog.feedbackCategories), 'Must define feedbackCategories');
        assert.strictEqual(catalog.feedbackCategories.length, 5);

        assert.ok(Array.isArray(catalog.communicationChannels), 'Must define communicationChannels');
        assert.strictEqual(catalog.communicationChannels.length, 2);

        assert.ok(Array.isArray(catalog.securityInvariants), 'Must define securityInvariants');
        assert.ok(catalog.securityInvariants.some(inv => inv.includes('Decoupled Feedback & Lifecycle Separation')));
        assert.ok(catalog.securityInvariants.some(inv => inv.includes('Mandatory Governance Notice Invariant')));
    });

    it('customer-support-portal.api.js exports all Module 30 preference and feedback functions', () => {
        const apiPath = path.join(projectRoot, 'frontend', 'app', 'user', 'help', 'customer-support-portal.api.js');
        assert.ok(fs.existsSync(apiPath), `API file not found at ${apiPath}`);

        const content = fs.readFileSync(apiPath, 'utf8');
        assert.ok(content.includes('export async function fetchCustomerSupportPreferences('), 'fetchCustomerSupportPreferences export missing');
        assert.ok(content.includes('export async function updateCustomerSupportPreferences('), 'updateCustomerSupportPreferences export missing');
        assert.ok(content.includes('export async function checkFeedbackEligibility('), 'checkFeedbackEligibility export missing');
        assert.ok(content.includes('export async function submitTicketFeedback('), 'submitTicketFeedback export missing');
        assert.ok(content.includes('export async function fetchTicketFeedback('), 'fetchTicketFeedback export missing');

        assert.ok(content.includes('/api/v1/support/preferences'), 'preferences endpoint missing');
        assert.ok(content.includes('/feedback/eligibility'), 'feedback eligibility endpoint missing');
        assert.ok(content.includes('/feedback'), 'feedback endpoint missing');
    });

    it('help.html contains Module 30 preferences controls and satisfaction rating components', () => {
        const htmlPath = path.join(projectRoot, 'frontend', 'app', 'user', 'help', 'help.html');
        assert.ok(fs.existsSync(htmlPath), `HTML file not found at ${htmlPath}`);

        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="hlp-open-preferences-btn"'), 'Open preferences button missing');
        assert.ok(html.includes('id="hlp-preferences-modal"'), 'Preferences modal missing');
        assert.ok(html.includes('id="hlp-pref-channel"'), 'Preferred channel select missing');
        assert.ok(html.includes('id="hlp-pref-email"'), 'Email preferences checkbox missing');
        assert.ok(html.includes('id="hlp-pref-inapp"'), 'In-app preferences checkbox missing');
        assert.ok(html.includes('id="hlp-pref-feedback"'), 'Feedback invitation checkbox missing');
        assert.ok(html.includes('id="hlp-pref-security"'), 'Mandatory security checkbox missing');
        assert.ok(html.includes('Mandatory Governance Policy:'), 'Mandatory security disclaimer missing');

        assert.ok(html.includes('id="timeline-feedback-section"'), 'Timeline feedback section missing');
        assert.ok(html.includes('id="timeline-feedback-form-container"'), 'Feedback form container missing');
        assert.ok(html.includes('id="timeline-star-rating-container"'), 'Star rating container missing');
        assert.ok(html.includes('hlp-feedback-star-btn'), 'Feedback star buttons missing');
        assert.ok(html.includes('id="timeline-feedback-category-select"'), 'Feedback category select missing');
        assert.ok(html.includes('id="timeline-feedback-comment-input"'), 'Feedback comment input missing');
        assert.ok(html.includes('id="timeline-submit-feedback-btn"'), 'Submit feedback button missing');
        assert.ok(html.includes('id="timeline-feedback-display-container"'), 'Feedback display container missing');
    });

    it('help.js implements refreshFeedbackUI, updateStarRatingUI, preferences handlers, and bindings', () => {
        const jsPath = path.join(projectRoot, 'frontend', 'app', 'user', 'help', 'help.js');
        assert.ok(fs.existsSync(jsPath), `help.js not found at ${jsPath}`);

        const js = fs.readFileSync(jsPath, 'utf8');
        assert.ok(js.includes('refreshFeedbackUI('), 'refreshFeedbackUI function missing');
        assert.ok(js.includes('updateStarRatingUI('), 'updateStarRatingUI function missing');
        assert.ok(js.includes('handleFeedbackSubmission('), 'handleFeedbackSubmission function missing');
        assert.ok(js.includes('openPreferencesModal('), 'openPreferencesModal function missing');
        assert.ok(js.includes('savePreferences('), 'savePreferences function missing');

        assert.ok(js.includes('hlp-open-preferences-btn'), 'hlp-open-preferences-btn binding missing');
        assert.ok(js.includes('hlp-save-preferences-btn'), 'hlp-save-preferences-btn binding missing');
        assert.ok(js.includes('timeline-submit-feedback-btn'), 'timeline-submit-feedback-btn binding missing');
        assert.ok(js.includes('hlp-feedback-star-btn'), 'hlp-feedback-star-btn binding missing');
    });

    it('Database migration V243.1 and schema.sql define customer_support_preferences and support_ticket_feedback', () => {
        const migrationPath = path.join(projectRoot, 'src', 'main', 'resources', 'db', 'manual', 'V243_1__customer_support_preferences_feedback_and_satisfaction.sql');
        assert.ok(fs.existsSync(migrationPath), `Migration V243_1 not found at ${migrationPath}`);

        const migrationSql = fs.readFileSync(migrationPath, 'utf8');
        assert.ok(migrationSql.includes('CREATE TABLE IF NOT EXISTS customer_support_preferences'), 'customer_support_preferences missing in migration');
        assert.ok(migrationSql.includes('CREATE TABLE IF NOT EXISTS support_ticket_feedback'), 'support_ticket_feedback missing in migration');
        assert.ok(migrationSql.includes('uq_stf_ticket_requester'), 'Unique constraint on ticket and requester missing in migration');

        const schemaPath = path.join(projectRoot, 'src', 'main', 'resources', 'db', 'schema.sql');
        assert.ok(fs.existsSync(schemaPath), `schema.sql not found at ${schemaPath}`);
        const schemaSql = fs.readFileSync(schemaPath, 'utf8');
        assert.ok(schemaSql.includes('customer_support_preferences'), 'customer_support_preferences missing in schema.sql');
        assert.ok(schemaSql.includes('support_ticket_feedback'), 'support_ticket_feedback missing in schema.sql');
    });
});

