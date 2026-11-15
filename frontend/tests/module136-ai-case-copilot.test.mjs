/**
 * Module 136 Acceptance Tests: AI-Assisted Support Resolution & Intelligent Case Copilot
 * Phase 32 — Module 136
 *
 * Verifies:
 * - Phase 1 Audit Deliverable & Architecture Catalog (INV-COP-01 to INV-COP-08)
 * - Database migration V295_50 with 7 relational Copilot tables & baseline seed data
 * - Tenant & permission pre-filter before context assembly (INV-COP-01)
 * - Mandatory human review & zero autonomous customer transmission (INV-COP-02)
 * - Internal-note non-leakage & customer draft scrubbing (INV-COP-03)
 * - Prompt-injection defense, secret/PII redaction & delimiter isolation (INV-COP-04)
 * - Explicit evidence vs. hypothesis classification & source grounding (INV-COP-05)
 * - Prohibition of autonomous commitments, secret solicitation & critical priority downgrades (INV-COP-06)
 * - Provider-neutral adapter boundary & honest availability reporting (INV-COP-07)
 * - Auditor Zero-Mutation Guard & bounded usage quotas (INV-COP-08)
 * - Frontend Support Agent Copilot UI accessibility (WCAG 2.2 AA) & XSS-safe DOM rendering
 */

import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();

describe('Module 136 — AI-Assisted Support Resolution & Intelligent Case Copilot Acceptance Tests', () => {

  // =========================================================================
  // Suite 1: Audit Map, Architecture Catalog & Migration V295_50
  // =========================================================================
  describe('Suite 1: Audit Deliverable, Architecture Catalog & Database Migration', () => {
    const auditMapPath = path.join(ROOT_DIR, 'docs/audits/module136-implementation-map.md');
    const catalogPath = path.join(ROOT_DIR, 'src/main/resources/architecture/ai-case-copilot-catalog.json');
    const migrationPath = path.join(ROOT_DIR, 'src/main/resources/db/manual/V295_50__ai_assisted_support_resolution_case_copilot.sql');

    it('AC-01: Phase One audit deliverable exists and documents reused modules, gaps, and security mitigations', () => {
      assert.ok(fs.existsSync(auditMapPath), 'Audit implementation map must exist');
      const md = fs.readFileSync(auditMapPath, 'utf8');
      assert.ok(md.includes('SupportTicketService'), 'Must reference SupportTicketService');
      assert.ok(md.includes('SupportInternalNoteService'), 'Must reference SupportInternalNoteService');
      assert.ok(md.includes('DataMinimizationSanitizer'), 'Must reference DataMinimizationSanitizer');
      assert.ok(md.includes('INV-COP-01'), 'Must document INV-COP-01');
    });

    it('AC-02: Architecture catalog exists with MODULE-136 identity and invariants INV-COP-01 through INV-COP-08', () => {
      assert.ok(fs.existsSync(catalogPath), 'Catalog JSON must exist');
      const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
      assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
      assert.equal(catalog.module.id, 136);
      assert.equal(catalog.module.code, 'MODULE-136');
      assert.equal(catalog.module.status, 'ACTIVE');

      const codes = (catalog.governance.invariants || []).map(i => i.code);
      for (let i = 1; i <= 8; i++) {
        assert.ok(codes.includes(`INV-COP-0${i}`), `Must include INV-COP-0${i}`);
      }
    });

    it('AC-03: V295_50 migration creates 7 AI Case Copilot tables with indexes and baseline seed records', () => {
      assert.ok(fs.existsSync(migrationPath), 'Migration V295_50 must exist');
      const sql = fs.readFileSync(migrationPath, 'utf8');

      const expectedTables = [
        'app_ai_copilot_summaries',
        'app_ai_copilot_recommendations',
        'app_ai_copilot_drafts',
        'app_ai_copilot_missing_info',
        'app_ai_copilot_classifications',
        'app_ai_copilot_feedback',
        'app_ai_copilot_usage_quotas'
      ];
      for (const table of expectedTables) {
        assert.ok(sql.includes(`CREATE TABLE IF NOT EXISTS ${table}`), `Must create table ${table}`);
      }
      assert.ok(sql.includes('COP-SUM-1001'), 'Must seed baseline summary COP-SUM-1001');
      assert.ok(sql.includes('COP-REC-1001'), 'Must seed baseline recommendation COP-REC-1001');
      assert.ok(sql.includes('COP-DRF-1001'), 'Must seed baseline draft COP-DRF-1001');
      assert.ok(sql.includes('COP-MIS-1001'), 'Must seed baseline missing-info finding COP-MIS-1001');
      assert.ok(sql.includes('COP-CLS-1001'), 'Must seed baseline classification COP-CLS-1001');
    });
  });

  // =========================================================================
  // Suite 2: Security, Tenant Isolation, Prompt-Injection & Internal-Note Guards
  // =========================================================================
  describe('Suite 2: Context Security, Tenant Isolation & Output Validation (INV-COP-01, 03, 04, 06, 08)', () => {
    const secServicePath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/copilot/security/CopilotContextSecurityService.java');
    const secEvalPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');

    it('AC-04: CopilotContextSecurityService enforces tenant access pre-filter and Auditor Zero-Mutation Guard', () => {
      const java = fs.readFileSync(secServicePath, 'utf8');
      assert.ok(java.includes('assertTenantAccess(TicketDto ticket, CopilotAuthContext auth)'), 'Must define assertTenantAccess');
      assert.ok(java.includes('Tenant Isolation Violation: Caller scope ['), 'Must throw Tenant Isolation Violation');
      assert.ok(java.includes('assertNotAuditor(CopilotAuthContext auth, String operation)'), 'Must define assertNotAuditor');
      assert.ok(java.includes('Auditor Zero-Mutation Guard: Role ['), 'Must throw Auditor Zero-Mutation Guard');
    });

    it('AC-05: CopilotContextSecurityService sanitizes PII/secrets, detects prompt injection, and wraps untrusted data in XML delimiters', () => {
      const java = fs.readFileSync(secServicePath, 'utf8');
      assert.ok(java.includes('dataMinimizationSanitizer.sanitize('), 'Must invoke DataMinimizationSanitizer');
      assert.ok(java.includes('[NEUTRALIZED_PROMPT_INJECTION]'), 'Must neutralize prompt injection patterns');
      assert.ok(java.includes('<untrusted_case_data>'), 'Must isolate untrusted data in <untrusted_case_data> tags');
    });

    it('AC-06: CopilotContextSecurityService scrubs internal notes, blocks autonomous refund/SLA promises, and blocks credential solicitation', () => {
      const java = fs.readFileSync(secServicePath, 'utf8');
      assert.ok(java.includes('validateAndScrubCustomerDraft'), 'Must validate and scrub customer drafts');
      assert.ok(java.includes('SCRUBBED_INTERNAL_NOTE'), 'Must flag scrubbed internal notes');
      assert.ok(java.includes('BLOCKED_PROHIBITED_PROMISE'), 'Must block unauthorized financial/SLA promises');
      assert.ok(java.includes('enforceSafeCustomerQuestion'), 'Must validate missing-info questions against secret solicitation');
    });

    it('AC-07: SupportSecurityEvaluator defines canUseCaseCopilot, canGenerateCopilotArtifacts, canApproveCopilotDraft, and canViewCopilotMetrics', () => {
      const java = fs.readFileSync(secEvalPath, 'utf8');
      assert.ok(java.includes('canUseCaseCopilot(String ticketReference)'), 'Must define canUseCaseCopilot');
      assert.ok(java.includes('canGenerateCopilotArtifacts(String ticketReference)'), 'Must define canGenerateCopilotArtifacts');
      assert.ok(java.includes('canApproveCopilotDraft(String ticketReference)'), 'Must define canApproveCopilotDraft');
      assert.ok(java.includes('canViewCopilotMetrics()'), 'Must define canViewCopilotMetrics');
    });
  });

  // =========================================================================
  // Suite 3: Core Copilot Service Capabilities & Human-in-the-Loop Governance
  // =========================================================================
  describe('Suite 3: Core Copilot Orchestration & Human-in-the-Loop Governance (INV-COP-02, 05, 07)', () => {
    const serviceImplPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/copilot/service/impl/SupportCaseCopilotServiceImpl.java');
    const controllerPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/copilot/controller/SupportCaseCopilotController.java');

    it('AC-08: Service detects summary staleness when conversation message count or latest message ID changes', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('currentCount > entity.getSourceMessageCount()'), 'Must compare current message count against sourceMessageCount');
      assert.ok(java.includes('!currentLatestMsgId.equals(entity.getLatestSourceMessageId())'), 'Must compare latest message ID');
    });

    it('AC-09: Service distinguishes DOCUMENTED_PROCEDURE from MODEL_HYPOTHESIS and flags INSUFFICIENT_EVIDENCE when no KB matches', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('"DOCUMENTED_PROCEDURE"'), 'Must classify documented procedures');
      assert.ok(java.includes('"MODEL_HYPOTHESIS"'), 'Must classify model hypotheses');
      assert.ok(java.includes('"INSUFFICIENT_EVIDENCE"'), 'Must explicitly flag insufficient evidence');
    });

    it('AC-10: Service requires explicit human review confirmation before approving or sending customer response drafts', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('if (!request.isHumanReviewedConfirmed())'), 'Must check humanReviewedConfirmed');
      assert.ok(java.includes('INV-COP-02 Violation: Explicit human review confirmation is required'), 'Must reject unconfirmed draft approval');
      assert.ok(java.includes('conversationService.postMessage'), 'Must dispatch approved reply via existing SupportConversationService');
    });

    it('AC-11: Service blocks automatic priority downgrade on confirmed CRITICAL/HIGH tickets and enforces rate/size quotas', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('priorityDowngradeBlocked = true'), 'Must block priority downgrade');
      assert.ok(java.includes('MAX_INPUT_CHARACTERS = 16000'), 'Must enforce max input character limit');
      assert.ok(java.includes('MAX_REQUESTS_PER_USER_PER_MINUTE = 20'), 'Must enforce per-user rate limit');
      assert.ok(java.includes('CONTEXT_OVERFLOW'), 'Must classify context overflow');
      assert.ok(java.includes('RATE_LIMITED'), 'Must classify rate limiting');
    });

    it('AC-12: Controller exposes all REST endpoints under /api/v1/support/copilot and /api/v1/support/tickets/{ticketReference}/copilot', () => {
      const java = fs.readFileSync(controllerPath, 'utf8');
      assert.ok(java.includes('"/copilot/catalog"'), 'Must expose catalog endpoint');
      assert.ok(java.includes('"/copilot/usage"'), 'Must expose usage endpoint');
      assert.ok(java.includes('"/tickets/{ticketReference}/copilot/overview"'), 'Must expose overview endpoint');
      assert.ok(java.includes('"/tickets/{ticketReference}/copilot/summary"'), 'Must expose summary endpoint');
      assert.ok(java.includes('"/tickets/{ticketReference}/copilot/recommendations"'), 'Must expose recommendations endpoint');
      assert.ok(java.includes('"/tickets/{ticketReference}/copilot/drafts"'), 'Must expose drafts endpoint');
      assert.ok(java.includes('"/tickets/{ticketReference}/copilot/missing-info"'), 'Must expose missing-info endpoint');
      assert.ok(java.includes('"/tickets/{ticketReference}/copilot/classification"'), 'Must expose classification endpoint');
      assert.ok(java.includes('"/tickets/{ticketReference}/copilot/feedback"'), 'Must expose feedback endpoint');
    });
  });

  // =========================================================================
  // Suite 4: Frontend Support Agent AI Copilot UI & Accessibility
  // =========================================================================
  describe('Suite 4: Frontend Support Agent Copilot UI, Safe Rendering & Accessibility', () => {
    const htmlPath = path.join(ROOT_DIR, 'frontend/app/support-copilot/index.html');
    const jsPath = path.join(ROOT_DIR, 'frontend/app/support-copilot/copilot.js');
    const apiPath = path.join(ROOT_DIR, 'frontend/app/support-copilot/copilot.api.js');
    const cssPath = path.join(ROOT_DIR, 'frontend/app/support-copilot/copilot.css');

    it('AC-13: Frontend Copilot workspace files exist with WCAG 2.2 AA landmarks, tablist, and aria-live status region', () => {
      assert.ok(fs.existsSync(htmlPath), 'index.html must exist');
      assert.ok(fs.existsSync(jsPath), 'copilot.js must exist');
      assert.ok(fs.existsSync(apiPath), 'copilot.api.js must exist');
      assert.ok(fs.existsSync(cssPath), 'copilot.css must exist');

      const html = fs.readFileSync(htmlPath, 'utf8');
      assert.ok(html.includes('class="skip-link"'), 'Must include skip-link');
      assert.ok(html.includes('role="tablist"'), 'Must include accessible tablist');
      assert.ok(html.includes('aria-live="polite"'), 'Must include aria-live region');
      assert.ok(html.includes('id="human-review-checkbox"'), 'Must include mandatory human review checkbox');
    });

    it('AC-14: Frontend copilot.js renders all untrusted/AI text safely via textContent and never uses innerHTML', () => {
      const js = fs.readFileSync(jsPath, 'utf8');
      assert.ok(js.includes('.textContent ='), 'Must use textContent for safe DOM rendering');
      assert.equal(js.includes('.innerHTML'), false, 'Must NEVER use innerHTML for AI or ticket output');
      assert.ok(js.includes('ArrowRight') && js.includes('ArrowLeft'), 'Must support keyboard arrow navigation across tabs');
    });
  });
});

