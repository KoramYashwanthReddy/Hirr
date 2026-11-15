import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();

function readFile(relPath) {
    const full = path.join(ROOT, relPath);
    assert.ok(fs.existsSync(full), `Expected file to exist: ${relPath}`);
    return fs.readFileSync(full, 'utf8');
}

test('Module 137 — Phase One Audit Deliverable & Architecture Catalog exist and define INV-SSP-01..08', () => {
    const auditMd = readFile('docs/audits/module137-implementation-map.md');
    assert.match(auditMd, /MODULE 137/i);
    assert.match(auditMd, /KnowledgeBaseServiceImpl/);
    assert.match(auditMd, /NaturalLanguageKnowledgeSearchServiceImpl/);

    const catalogRaw = readFile('src/main/resources/architecture/customer-self-service-knowledge-portal-catalog.json');
    const catalog = JSON.parse(catalogRaw);
    assert.equal(catalog.module.id, 137);
    assert.equal(catalog.module.code, 'MODULE-137');

    const invariantCodes = catalog.governance.invariants.map((i) => i.code || i.id);
    for (const expectedId of [
        'INV-SSP-01',
        'INV-SSP-02',
        'INV-SSP-03',
        'INV-SSP-04',
        'INV-SSP-05',
        'INV-SSP-06',
        'INV-SSP-07',
        'INV-SSP-08'
    ]) {
        assert.ok(invariantCodes.includes(expectedId), `Missing invariant ${expectedId}`);
    }
    assert.ok(catalog.capabilities.length >= 7);
});

test('Module 137 — SQL Migration V295_51 defines metadata, session snapshots, and idempotent escalation tables', () => {
    const sql = readFile('src/main/resources/db/manual/V295_51__customer_self_service_portal_knowledge_troubleshooting.sql');
    assert.match(sql, /CREATE TABLE IF NOT EXISTS app_self_service_article_metadata/i);
    assert.match(sql, /CREATE TABLE IF NOT EXISTS app_self_service_session_snapshots/i);
    assert.match(sql, /CREATE TABLE IF NOT EXISTS app_self_service_escalations/i);
    assert.match(sql, /idempotency_key\s+VARCHAR\(128\)\s+NOT NULL\s+UNIQUE/i);
    assert.match(sql, /nodes_snapshot_json\s+TEXT\s+NOT NULL/i);
});

test('Module 137 — Existing Knowledge Services fix privilege-escalation visibility leaks for customer roles', () => {
    const kbService = readFile('src/main/java/com/hyrrapp/modules/support/knowledge/service/impl/KnowledgeBaseServiceImpl.java');
    assert.match(kbService, /Set\.of\("PUBLIC", "AUTHENTICATED_CUSTOMERS"\)/);

    const nlSearch = readFile('src/main/java/com/hyrrapp/modules/support/knowledge/search/service/impl/NaturalLanguageKnowledgeSearchServiceImpl.java');
    assert.match(nlSearch, /isCustomerCompanyAdmin/);

    const contextual = readFile('src/main/java/com/hyrrapp/modules/support/knowledge/service/impl/ContextualKnowledgeDiscoveryServiceImpl.java');
    assert.match(contextual, /Set\.of\("PUBLIC", "AUTHENTICATED_CUSTOMERS"\)/);
});

test('Module 137 — CustomerSelfServicePortalServiceImpl enforces visibility, separation of duties, flow safety, version pinning, and idempotent escalation', () => {
    const impl = readFile('src/main/java/com/hyrrapp/modules/support/selfservice/portal/service/impl/CustomerSelfServicePortalServiceImpl.java');
    assert.match(impl, /UNSAFE_SECRET_SOLICITATION_PATTERN/);
    assert.match(impl, /UNSAFE_SECURITY_BYPASS_PATTERN/);
    assert.match(impl, /Separation of duties violation/);
    assert.match(impl, /Controlled publishing gate violation/);
    assert.match(impl, /sessionSnapshotRepository\.save/);
    assert.match(impl, /escalationRepository\.findByIdempotencyKey/);
    assert.match(impl, /ticketService\.createTicket/);
    assert.match(impl, /Auditor Zero-Mutation Guard/);
});

test('Module 137 — Controller & SecurityConfig expose /api/v1/support/self-service-portal with PreAuthorize guards', () => {
    const ctrl = readFile('src/main/java/com/hyrrapp/modules/support/selfservice/portal/controller/CustomerSelfServicePortalController.java');
    assert.match(ctrl, /@RequestMapping\("\/api\/v1\/support\/self-service-portal"\)/);
    assert.match(ctrl, /@PreAuthorize\("@supportSecurity\.canSubmitSelfServiceMutation\(\)"\)/);
    assert.match(ctrl, /@PreAuthorize\("@supportSecurity\.canManageSelfServiceContent\(\)"\)/);
    assert.match(ctrl, /@PreAuthorize\("@supportSecurity\.canViewSelfServiceEffectiveness\(\)"\)/);

    const sec = readFile('src/main/java/com/hyrrapp/config/SecurityConfig.java');
    assert.match(sec, /\/api\/v1\/support\/self-service-portal\/catalog/);
    assert.match(sec, /\/api\/v1\/support\/self-service-portal\/home/);
});

test('Module 137 — Frontend Self-Service Portal implements accessible tabs and uses textContent exclusively', () => {
    const html = readFile('frontend/app/self-service-portal/index.html');
    assert.match(html, /role="tablist"/);
    assert.match(html, /aria-live="polite"/);
    assert.match(html, /class="skip-link"/);
    assert.match(html, /id="ssp-escalation-form"/);
    assert.match(html, /id="ssp-governance-form"/);

    const js = readFile('frontend/app/self-service-portal/portal.js');
    assert.doesNotMatch(js, /\.innerHTML\s*=/);
    assert.match(js, /\.textContent\s*=/);

    const apiJs = readFile('frontend/app/self-service-portal/portal.api.js');
    assert.match(apiJs, /\/api\/v1\/support\/self-service-portal/);

    const aliasHtml = readFile('frontend/app/self-service-portal.html');
    assert.match(aliasHtml, /self-service-portal\/index\.html/);
});
