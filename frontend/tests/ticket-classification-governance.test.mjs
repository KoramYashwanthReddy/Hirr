import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 22: Ticket Categories, Subcategories, Tags & Configurable Custom Fields', () => {

  it('Suite 1: UI DOM Structure and Component Verification', () => {
    const htmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
    assert.strictEqual(fs.existsSync(htmlPath), true, 'index.html must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.strictEqual(html.includes('ticket-container'), true, 'Must include ticket-container');
    assert.strictEqual(html.includes('kpi-categories'), true, 'Must include categories KPI');
    assert.strictEqual(html.includes('kpi-fields-tags'), true, 'Must include fields and tags KPI');

    // Classification elements in ticket creation form
    assert.strictEqual(html.includes('id="input-ticket-category"'), true, 'Must include category selector');
    assert.strictEqual(html.includes('id="input-ticket-subcategory"'), true, 'Must include subcategory selector');
    assert.strictEqual(html.includes('id="container-ticket-tags"'), true, 'Must include tags container');
    assert.strictEqual(html.includes('id="container-custom-fields"'), true, 'Must include custom fields container');

    // Classification Tab and Admin Tables
    assert.strictEqual(html.includes('data-tab="classification"'), true, 'Must include classification tab');
    assert.strictEqual(html.includes('id="table-categories-admin"'), true, 'Must include categories admin table');
    assert.strictEqual(html.includes('id="table-tags-admin"'), true, 'Must include tags admin table');
    assert.strictEqual(html.includes('id="table-custom-fields-admin"'), true, 'Must include custom fields admin table');
  });

  it('Suite 2: API Client and Catalog Fallback Governance', () => {
    const apiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
    assert.strictEqual(fs.existsSync(apiPath), true, 'api.js must exist');

    const apiCode = fs.readFileSync(apiPath, 'utf8');
    assert.strictEqual(apiCode.includes('fetchClassificationSummary'), true, 'Must define fetchClassificationSummary');
    assert.strictEqual(apiCode.includes('fetchActiveCategories'), true, 'Must define fetchActiveCategories');
    assert.strictEqual(apiCode.includes('fetchSubcategoriesByCategory'), true, 'Must define fetchSubcategoriesByCategory');
    assert.strictEqual(apiCode.includes('fetchActiveTags'), true, 'Must define fetchActiveTags');
    assert.strictEqual(apiCode.includes('fetchApplicableCustomFields'), true, 'Must define fetchApplicableCustomFields');
    assert.strictEqual(apiCode.includes('createCategory'), true, 'Must define createCategory');
    assert.strictEqual(apiCode.includes('createSubcategory'), true, 'Must define createSubcategory');
    assert.strictEqual(apiCode.includes('createTag'), true, 'Must define createTag');
    assert.strictEqual(apiCode.includes('createCustomFieldDefinition'), true, 'Must define createCustomFieldDefinition');
    assert.strictEqual(apiCode.includes('ticket-classification-catalog.json'), true, 'Must reference ticket-classification-catalog.json');
  });

  it('Suite 3: Machine-Readable Specification and Catalog Verification', () => {
    const jsonPath = path.resolve('src/main/resources/architecture/ticket-classification-catalog.json');
    assert.strictEqual(fs.existsSync(jsonPath), true, 'classification catalog JSON must exist');

    const catalog = JSON.parse(fs.readFileSync(jsonPath, 'utf8'));
    assert.strictEqual(catalog.module, '22', 'Module must be 22');
    assert.strictEqual(catalog.phase.includes('Phase 5'), true, 'Phase must include Phase 5');
    assert.strictEqual(catalog.summary.totalCategories, 8, 'Must declare 8 baseline categories');
    assert.strictEqual(catalog.summary.activeCategories, 8, 'Must declare 8 active categories');
    assert.strictEqual(catalog.summary.totalSubcategories, 18, 'Must declare 18 subcategories');
    assert.strictEqual(catalog.summary.totalTags, 6, 'Must declare 6 tags');
    assert.strictEqual(catalog.summary.totalCustomFields, 6, 'Must declare 6 custom fields');

    // Verify categories and subcategories
    assert.strictEqual(Array.isArray(catalog.categories), true, 'categories must be an array');
    assert.strictEqual(catalog.categories.length, 8, 'Must contain 8 categories');
    assert.strictEqual(Array.isArray(catalog.subcategories), true, 'subcategories must be an array');
    assert.strictEqual(catalog.subcategories.length, 18, 'Must contain 18 subcategories');

    // Verify custom fields
    assert.strictEqual(Array.isArray(catalog.customFields), true, 'customFields must be an array');
    assert.strictEqual(catalog.customFields.length, 6, 'Must contain 6 custom fields');

    // Verify security guarantees
    assert.strictEqual(Array.isArray(catalog.securityInvariants), true, 'securityInvariants must be an array');
    assert.strictEqual(catalog.securityInvariants.some(g => g.includes('Hierarchical Category/Subcategory Validation')), true, 'Must guarantee hierarchical validation');
    assert.strictEqual(catalog.securityInvariants.some(g => g.includes('Server-Side Custom Field Enforcement')), true, 'Must guarantee custom field enforcement');
    assert.strictEqual(catalog.securityInvariants.some(g => g.includes('Tag Normalization & Deduplication')), true, 'Must guarantee tag normalization');
  });

  it('Suite 4: Database Migration and DDL Verification', () => {
    const migrationPath = path.resolve('src/main/resources/db/manual/V238_1__ticket_categories_subcategories_tags_and_custom_fields.sql');
    assert.strictEqual(fs.existsSync(migrationPath), true, 'V238_1 migration must exist');

    const migrationSql = fs.readFileSync(migrationPath, 'utf8');
    assert.strictEqual(migrationSql.includes('CREATE TABLE IF NOT EXISTS support_ticket_categories'), true, 'Must create support_ticket_categories table');
    assert.strictEqual(migrationSql.includes('CREATE TABLE IF NOT EXISTS support_ticket_subcategories'), true, 'Must create support_ticket_subcategories table');
    assert.strictEqual(migrationSql.includes('CREATE TABLE IF NOT EXISTS support_ticket_tags'), true, 'Must create support_ticket_tags table');
    assert.strictEqual(migrationSql.includes('CREATE TABLE IF NOT EXISTS support_ticket_tag_associations'), true, 'Must create support_ticket_tag_associations table');
    assert.strictEqual(migrationSql.includes('CREATE TABLE IF NOT EXISTS support_custom_field_definitions'), true, 'Must create support_custom_field_definitions table');
    assert.strictEqual(migrationSql.includes('CREATE TABLE IF NOT EXISTS support_ticket_custom_field_values'), true, 'Must create support_ticket_custom_field_values table');

    // Verify schema.sql synchronization
    const schemaPath = path.resolve('src/main/resources/db/schema.sql');
    const schemaSql = fs.readFileSync(schemaPath, 'utf8');
    assert.strictEqual(schemaSql.includes('CREATE TABLE IF NOT EXISTS support_ticket_categories'), true, 'schema.sql must contain support_ticket_categories');
    assert.strictEqual(schemaSql.includes('CREATE TABLE IF NOT EXISTS support_ticket_subcategories'), true, 'schema.sql must contain support_ticket_subcategories');
    assert.strictEqual(schemaSql.includes('CREATE TABLE IF NOT EXISTS support_custom_field_definitions'), true, 'schema.sql must contain support_custom_field_definitions');
  });

  it('Suite 5: Admin Navigation and Routing Registration', () => {
    const adminHtmlPath = path.resolve('frontend/app/admin/index.html');
    const adminHtml = fs.readFileSync(adminHtmlPath, 'utf8');
    assert.strictEqual(adminHtml.includes('support-tickets/style.css'), true, 'Must link support-tickets/style.css');
    assert.strictEqual(adminHtml.includes('data-view="support-tickets"'), true, 'Must have nav item for support-tickets');
    assert.strictEqual(adminHtml.includes('id="view-support-tickets"'), true, 'Must define view container for support-tickets');
    assert.strictEqual(adminHtml.includes('ensureSupportTicketsViewLoaded'), true, 'Must hook ensureSupportTicketsViewLoaded in fnMap');

    const adminScriptPath = path.resolve('frontend/app/admin/script.js');
    const adminScript = fs.readFileSync(adminScriptPath, 'utf8');
    assert.strictEqual(adminScript.includes('ensureSupportTicketsViewLoaded'), true, 'Must export ensureSupportTicketsViewLoaded in script.js');
  });

});

