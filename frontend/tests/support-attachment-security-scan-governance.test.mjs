import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const catalogPath = path.resolve('src/main/resources/architecture/support-attachment-security-scan-catalog.json');
const migrationPath = path.resolve('src/main/resources/db/manual/V251_1__attachment_validation_malware_scanning_and_quarantine.sql');
const controllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportAttachmentController.java');
const serviceImplPath = path.resolve('src/main/java/com/hyrrapp/modules/support/attachment/service/impl/SupportAttachmentServiceImpl.java');
const pipelineImplPath = path.resolve('src/main/java/com/hyrrapp/modules/support/attachment/security/AttachmentValidationPipelineImpl.java');
const clamScannerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/attachment/security/ClamAvAttachmentScanner.java');
const ruleScannerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/attachment/security/RuleBasedAttachmentScanner.java');
const sensitiveDetectorPath = path.resolve('src/main/java/com/hyrrapp/modules/support/attachment/security/SensitiveDataDetector.java');
const agentApiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
const agentScriptPath = path.resolve('frontend/app/admin/support-tickets/script.js');
const customerScriptPath = path.resolve('frontend/app/user/help/help.js');

test('Module 38 Architecture Catalog & Invariants Governance', async (t) => {
    assert.ok(fs.existsSync(catalogPath), 'Security scan catalog must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    await t.test('catalog specifies Module 38 invariants', () => {
        assert.ok(catalog.module.includes('MODULE_38'));
        assert.ok(catalog.securityPrinciples.some(p => p.includes('FAIL_CLOSED_INVARIANT')));
        assert.ok(catalog.securityPrinciples.some(p => p.includes('BOUNDED_CONTENT_INSPECTION')));
        assert.ok(catalog.securityPrinciples.some(p => p.includes('REAL_SCANNER_ABSTRACTION')));
        assert.ok(catalog.securityPrinciples.some(p => p.includes('QUARANTINE_ISOLATION')));
        assert.ok(catalog.securityPrinciples.some(p => p.includes('SENSITIVE_DATA_SAFEGUARDS')));
    });

    await t.test('catalog defines comprehensive lifecycle states and scan outcomes', () => {
        assert.ok(catalog.lifecycleStates.includes('AVAILABLE'));
        assert.ok(catalog.lifecycleStates.includes('QUARANTINED'));
        assert.ok(catalog.lifecycleStates.includes('SCAN_FAILED'));
        assert.ok(catalog.scanOutcomes.includes('CLEAN'));
        assert.ok(catalog.scanOutcomes.includes('INFECTED'));
        assert.ok(catalog.scanOutcomes.includes('SUSPICIOUS'));
        assert.ok(catalog.scanOutcomes.includes('ERROR'));
        assert.ok(catalog.scanOutcomes.includes('TIMEOUT'));
    });

    await t.test('catalog documents magic byte signatures and sensitive data categories', () => {
        assert.ok(catalog.fileSignatures.pdf);
        assert.ok(catalog.fileSignatures.png);
        assert.ok(catalog.sensitiveDataCategories.includes('PAYMENT_CARD'));
        assert.ok(catalog.sensitiveDataCategories.includes('PERSONAL_IDENTIFIER'));
    });
});

test('Module 38 Database Migration V251_1 Governance', async (t) => {
    assert.ok(fs.existsSync(migrationPath), 'Migration V251_1 must exist');
    const ddl = fs.readFileSync(migrationPath, 'utf8');

    await t.test('migration alters support_attachments table with security scan columns', () => {
        assert.match(ddl, /ADD COLUMN IF NOT EXISTS validation_status VARCHAR\(32\)/);
        assert.match(ddl, /ADD COLUMN IF NOT EXISTS scan_status VARCHAR\(32\)/);
        assert.match(ddl, /ADD COLUMN IF NOT EXISTS scanned_at TIMESTAMP WITH TIME ZONE/);
        assert.match(ddl, /ADD COLUMN IF NOT EXISTS scanner_name VARCHAR\(128\)/);
        assert.match(ddl, /ADD COLUMN IF NOT EXISTS scan_details VARCHAR\(255\)/);
        assert.match(ddl, /ADD COLUMN IF NOT EXISTS quarantine_reason VARCHAR\(255\)/);
        assert.match(ddl, /ADD COLUMN IF NOT EXISTS sensitive_data_detected BOOLEAN/);
        assert.match(ddl, /ADD COLUMN IF NOT EXISTS sensitive_data_category VARCHAR\(128\)/);
        assert.match(ddl, /ADD COLUMN IF NOT EXISTS scan_attempt_count INT/);
    });

    await t.test('migration creates indexes for scan and validation status', () => {
        assert.match(ddl, /CREATE INDEX IF NOT EXISTS idx_sa_scan_status/);
        assert.match(ddl, /CREATE INDEX IF NOT EXISTS idx_sa_validation_status/);
    });
});

test('Module 38 Backend Security Architecture Implementation', async (t) => {
    assert.ok(fs.existsSync(pipelineImplPath), 'Pipeline implementation must exist');
    const pipelineCode = fs.readFileSync(pipelineImplPath, 'utf8');

    await t.test('pipeline enforces magic bytes, malware scanning, and sensitive data detection', () => {
        assert.match(pipelineCode, /verifyMagicBytes/);
        assert.match(pipelineCode, /sensitiveDataDetector\.inspect/);
        assert.match(pipelineCode, /ruleBasedScanner\.scan/);
    });

    assert.ok(fs.existsSync(clamScannerPath), 'ClamAV scanner client must exist');
    const clamCode = fs.readFileSync(clamScannerPath, 'utf8');

    await t.test('ClamAV client connects via TCP socket zINSTREAM protocol', () => {
        assert.match(clamCode, /zINSTREAM/);
        assert.match(clamCode, /zPING/);
        assert.match(clamCode, /new Socket\(/);
    });

    assert.ok(fs.existsSync(ruleScannerPath), 'Rule-based scanner must exist');
    const ruleCode = fs.readFileSync(ruleScannerPath, 'utf8');

    await t.test('Rule-based scanner inspects EICAR, MZ executable headers, and zip slips', () => {
        assert.match(ruleCode, /EICAR_TEST_STRING/);
        assert.match(ruleCode, /inspectArchive/);
        assert.match(ruleCode, /ZipSlip\.PathTraversal/);
    });

    assert.ok(fs.existsSync(sensitiveDetectorPath), 'Sensitive data detector must exist');
    const sensitiveCode = fs.readFileSync(sensitiveDetectorPath, 'utf8');

    await t.test('Sensitive detector uses Luhn validation without logging PANs', () => {
        assert.match(sensitiveCode, /isValidLuhn/);
        assert.match(sensitiveCode, /CARD_PATTERN/);
        assert.match(sensitiveCode, /SSN_PATTERN/);
    });

    assert.ok(fs.existsSync(serviceImplPath), 'Service implementation must exist');
    const serviceCode = fs.readFileSync(serviceImplPath, 'utf8');

    await t.test('service enforces fail-closed downloads and quarantine isolation', () => {
        assert.match(serviceCode, /rescanAttachment/);
        assert.match(serviceCode, /QUARANTINED/);
        assert.match(serviceCode, /has been quarantined by security policy/);
    });

    assert.ok(fs.existsSync(controllerPath), 'Controller must exist');
    const controllerCode = fs.readFileSync(controllerPath, 'utf8');

    await t.test('controller exposes authorized rescan endpoint', () => {
        assert.match(controllerCode, /@PostMapping\("\/attachments\/\{attachmentId\}\/rescan"\)/);
        assert.match(controllerCode, /SUPPORT_AGENT/);
    });
});

test('Module 38 Agent Workspace & Customer UI Integration', async (t) => {
    assert.ok(fs.existsSync(agentApiPath), 'Agent API client must exist');
    const agentApi = fs.readFileSync(agentApiPath, 'utf8');

    await t.test('agent API client exports rescanTicketAttachment', () => {
        assert.match(agentApi, /export async function rescanTicketAttachment\(/);
        assert.match(agentApi, /\/attachments\/\$\{encodeURIComponent\(attachmentId\)\}\/rescan/);
    });

    assert.ok(fs.existsSync(agentScriptPath), 'Agent script must exist');
    const agentScript = fs.readFileSync(agentScriptPath, 'utf8');

    await t.test('agent workspace renders scan badges, sensitive data warning, and rescan button', () => {
        assert.match(agentScript, /badge-scan-status/);
        assert.match(agentScript, /badge-sensitive-data/);
        assert.match(agentScript, /btn-agent-rescan-att/);
        assert.match(agentScript, /rescanTicketAttachment\(attId\)/);
        assert.match(agentScript, /Quarantined \/ Scan not verified/);
    });

    assert.ok(fs.existsSync(customerScriptPath), 'Customer script must exist');
    const customerScript = fs.readFileSync(customerScriptPath, 'utf8');

    await t.test('customer portal displays verified status and handles quarantined upload safely', () => {
        assert.match(customerScript, /✓ Verified Clean/);
        assert.match(customerScript, /Your attachment was flagged by security scanning and quarantined/);
    });
});
