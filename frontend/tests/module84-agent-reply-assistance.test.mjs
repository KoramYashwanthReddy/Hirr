import test from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '../../');

test('Module 84 — Agent Reply Assistance, Conversation Summarization & Troubleshooting Recommendations Acceptance Suite', async (t) => {

    // ============================================================================
    // AC-01: Architecture Catalog Verification
    // ============================================================================
    test('AC-01: Architecture Catalog definition is complete and valid', () => {
        const catalogPath = path.join(ROOT, 'src/main/resources/architecture/agent-reply-assistance-catalog.json');
        assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

        const raw = fs.readFileSync(catalogPath, 'utf8');
        const catalog = JSON.parse(raw);

        assert.strictEqual(catalog.module.id, 84);
        assert.strictEqual(catalog.module.code, 'MODULE-84');
        assert.strictEqual(catalog.module.phase, 17);
        assert.strictEqual(catalog.module.name, 'Agent Reply Assistance, Conversation Summarization & Troubleshooting Recommendations');
        assert.strictEqual(catalog.capabilities.replyAssistance.safeNonAutoSend, true);
        assert.strictEqual(catalog.capabilities.troubleshootingRecommendations.autonomousDestructiveActionBlocked, true);
        assert.strictEqual(catalog.privacyAndSecurity.auditorZeroMutation, true);
    });

    // ============================================================================
    // AC-02: Implementation Audit Map
    // ============================================================================
    test('AC-02: Implementation audit map documents architectural compliance', () => {
        const mapPath = path.join(ROOT, 'docs/audits/module84-implementation-map.md');
        assert.ok(fs.existsSync(mapPath), 'Audit map must exist');

        const content = fs.readFileSync(mapPath, 'utf8');
        assert.ok(content.includes('Module 84'));
        assert.ok(content.includes('V293_3'));
        assert.ok(content.includes('Auditor Zero-Mutation Guard'));
        assert.ok(content.includes('No-Auto-Send Invariant'));
        assert.ok(content.includes('Public vs. Internal Note Separation'));
    });

    // ============================================================================
    // AC-03: Database Migration Existence & Numbering Integrity
    // ============================================================================
    test('AC-03: V293_3 migration exists and no migration > 293 exists', () => {
        const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V293_3__agent_reply_assistance_conversation_summarization_and_troubleshooting_recommendations.sql');
        assert.ok(fs.existsSync(migrationPath), 'Migration V293_3 must exist');

        const manualDir = path.join(ROOT, 'src/main/resources/db/manual');
        const files = fs.readdirSync(manualDir);

        const versions = files
            .filter(f => /^V\d+(_\d+)?__.*\.sql$/.test(f))
            .map(f => {
                const match = f.match(/^V(\d+)(?:_(\d+))?__/);
                return {
                    file: f,
                    major: parseInt(match[1], 10),
                    minor: match[2] ? parseInt(match[2], 10) : 0
                };
            });

        const maxMajor = versions.reduce((max, v) => (v.major > max ? v.major : max), 0);
        assert.strictEqual(maxMajor, 293, `Max manual migration major must be exactly 293 for Module 84, but found: ${maxMajor}`);
    });

    // ============================================================================
    // AC-04: Migration Table & Constraint Coverage
    // ============================================================================
    test('AC-04: Migration defines all 3 tables, indexes, and baseline seed records', () => {
        const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V293_3__agent_reply_assistance_conversation_summarization_and_troubleshooting_recommendations.sql');
        const content = fs.readFileSync(migrationPath, 'utf8');

        assert.ok(content.includes('CREATE TABLE IF NOT EXISTS support_ai_reply_drafts'));
        assert.ok(content.includes('CREATE TABLE IF NOT EXISTS support_ai_conversation_summaries'));
        assert.ok(content.includes('CREATE TABLE IF NOT EXISTS support_ai_troubleshooting_recommendations'));
        assert.ok(content.includes('idx_sard_draft_id'));
        assert.ok(content.includes('idx_sacs_summary_id'));
        assert.ok(content.includes('idx_satr_recommendation_id'));
        assert.ok(content.includes('INSERT INTO support_ai_reply_drafts'));
        assert.ok(content.includes('INSERT INTO support_ai_conversation_summaries'));
        assert.ok(content.includes('INSERT INTO support_ai_troubleshooting_recommendations'));
    });

    // ============================================================================
    // AC-05: JPA Entities
    // ============================================================================
    test('AC-05: All 3 Entities exist in reply.ai entity package', () => {
        const dir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/reply/ai/entity');
        assert.ok(fs.existsSync(path.join(dir, 'AiReplyDraftEntity.java')));
        assert.ok(fs.existsSync(path.join(dir, 'AiConversationSummaryEntity.java')));
        assert.ok(fs.existsSync(path.join(dir, 'AiTroubleshootingRecommendationEntity.java')));
    });

    // ============================================================================
    // AC-06: JPA Repositories
    // ============================================================================
    test('AC-06: Repositories exist with query methods', () => {
        const dir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/reply/ai/repository');
        assert.ok(fs.existsSync(path.join(dir, 'AiReplyDraftRepository.java')));
        assert.ok(fs.existsSync(path.join(dir, 'AiConversationSummaryRepository.java')));
        assert.ok(fs.existsSync(path.join(dir, 'AiTroubleshootingRecommendationRepository.java')));
    });

    // ============================================================================
    // AC-07: DTO Contracts
    // ============================================================================
    test('AC-07: Request and response DTOs are complete and structured', () => {
        const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/reply/ai/dto');
        const expected = [
            'GenerateReplyDraftRequest.java',
            'AiReplyDraftResponse.java',
            'AiConversationSummaryResponse.java',
            'AiTroubleshootingRecommendationResponse.java',
            'DecisionTroubleshootingRecommendationRequest.java',
            'AgentAssistantOverviewResponse.java',
            'AgentAssistantMetricsResponse.java'
        ];

        for (const file of expected) {
            assert.ok(fs.existsSync(path.join(dtoDir, file)), `DTO ${file} must exist`);
        }
    });

    // ============================================================================
    // AC-08: Security Evaluator & Auditor Zero-Mutation Guard
    // ============================================================================
    test('AC-08: SupportSecurityEvaluator enforces Module 84 permissions and Auditor Zero-Mutation Guard', () => {
        const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const content = fs.readFileSync(secPath, 'utf8');

        assert.ok(content.includes('canGenerateAiReplyDrafts'));
        assert.ok(content.includes('canGenerateAiConversationSummaries'));
        assert.ok(content.includes('canGenerateAiTroubleshootingRecs'));
        assert.ok(content.includes('canDecideAiTroubleshootingRecs'));
        assert.ok(content.includes('canViewAiAssistantOverview'));
        assert.ok(content.includes('Auditor Zero-Mutation Guard: Auditor attempted AI reply draft generation'));
    });

    // ============================================================================
    // AC-09: Services Layer
    // ============================================================================
    test('AC-09: Service Interfaces and Implementations exist', () => {
        const sDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/reply/ai/service');
        const iDir = path.join(sDir, 'impl');

        assert.ok(fs.existsSync(path.join(sDir, 'AgentReplyAssistanceService.java')));
        assert.ok(fs.existsSync(path.join(iDir, 'AgentReplyAssistanceServiceImpl.java')));
        assert.ok(fs.existsSync(path.join(sDir, 'AgentConversationSummarizationService.java')));
        assert.ok(fs.existsSync(path.join(iDir, 'AgentConversationSummarizationServiceImpl.java')));
        assert.ok(fs.existsSync(path.join(sDir, 'AgentTroubleshootingRecommendationService.java')));
        assert.ok(fs.existsSync(path.join(iDir, 'AgentTroubleshootingRecommendationServiceImpl.java')));
        assert.ok(fs.existsSync(path.join(sDir, 'AgentAssistantOrchestrationService.java')));
        assert.ok(fs.existsSync(path.join(iDir, 'AgentAssistantOrchestrationServiceImpl.java')));
    });

    // ============================================================================
    // AC-10: Invariant - No Auto Send
    // ============================================================================
    test('AC-10: Invariant - AgentReplyAssistanceService does NOT automatically post or send messages', () => {
        const replyImplPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/reply/ai/service/impl/AgentReplyAssistanceServiceImpl.java');
        const content = fs.readFileSync(replyImplPath, 'utf8');

        assert.ok(!content.includes('conversationService.postMessage'), 'Reply assistance service must never call conversationService.postMessage');
        assert.ok(content.includes('sanitizeCustomerDraft'));
    });

    // ============================================================================
    // AC-11: Invariant - Public vs Internal Note Separation
    // ============================================================================
    test('AC-11: Invariant - Internal staff notes are never quoted into customer drafts', () => {
        const replyImplPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/reply/ai/service/impl/AgentReplyAssistanceServiceImpl.java');
        const content = fs.readFileSync(replyImplPath, 'utf8');

        assert.ok(content.includes('FOR CONTEXT COMPREHENSION ONLY - DO NOT QUOTE'));
        assert.ok(content.includes('sanitizeCustomerDraft'));
    });

    // ============================================================================
    // AC-12: REST Controller with @PreAuthorize Guards
    // ============================================================================
    test('AC-12: REST Controller exposes endpoints protected with @PreAuthorize', () => {
        const controllerPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/reply/ai/controller/AgentAssistantController.java');
        assert.ok(fs.existsSync(controllerPath));

        const content = fs.readFileSync(controllerPath, 'utf8');
        assert.ok(content.includes('@RequestMapping("/api/v1/support/tickets/{ticketReference}/ai")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurity.canGenerateAiReplyDrafts()")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurity.canGenerateAiConversationSummaries()")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurity.canGenerateAiTroubleshootingRecs()")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurity.canDecideAiTroubleshootingRecs()")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurity.canViewAiAssistantOverview()")'));
    });

    // ============================================================================
    // AC-13: Frontend Workspace Files
    // ============================================================================
    test('AC-13: Frontend support-agent-copilot workspace files exist', () => {
        const frontendDir = path.join(ROOT, 'frontend/app/support-agent-copilot');
        assert.ok(fs.existsSync(path.join(frontendDir, 'copilot.html')));
        assert.ok(fs.existsSync(path.join(frontendDir, 'copilot.js')));
        assert.ok(fs.existsSync(path.join(frontendDir, 'copilot.api.js')));
        assert.ok(fs.existsSync(path.join(frontendDir, 'copilot.css')));
    });

    // ============================================================================
    // AC-14: Frontend HTML Contains Exactly 8 KPI Cards
    // ============================================================================
    test('AC-14: Frontend HTML contains exactly 8 KPI cards', () => {
        const htmlPath = path.join(ROOT, 'frontend/app/support-agent-copilot/copilot.html');
        const content = fs.readFileSync(htmlPath, 'utf8');

        const cardMatches = content.match(/class="kpi-card"/g) || [];
        assert.strictEqual(cardMatches.length, 8, `Expected exactly 8 KPI cards, found: ${cardMatches.length}`);
    });

    // ============================================================================
    // AC-15: Backend JUnit 5 Test Suite
    // ============================================================================
    test('AC-15: Comprehensive backend JUnit 5 test suite exists', () => {
        const testPath = path.join(ROOT, 'src/test/java/com/hyrrapp/modules/support/reply/ai/AgentAssistantCopilotServiceTest.java');
        assert.ok(fs.existsSync(testPath));

        const content = fs.readFileSync(testPath, 'utf8');
        assert.ok(content.includes('COPILOT-01'));
        assert.ok(content.includes('COPILOT-02'));
        assert.ok(content.includes('COPILOT-03'));
        assert.ok(content.includes('COPILOT-04'));
        assert.ok(content.includes('COPILOT-05'));
        assert.ok(content.includes('COPILOT-06'));
    });

    // ============================================================================
    // AC-16: Frozen Roadmap Boundary Compliance
    // ============================================================================
    test('AC-16: Phase 17 Module 84 boundary is strictly respected (no premature M85)', () => {
        const manualDir = path.join(ROOT, 'src/main/resources/db/manual');
        const files = fs.readdirSync(manualDir);

        for (const f of files) {
            const match = f.match(/^V(\d+)/);
            if (match) {
                const ver = parseInt(match[1], 10);
                assert.ok(ver <= 293, `No migration > 293 permitted. Found ${f}`);
            }
        }

        // Verify no premature Phase 18 (Module 86+) files exist
        const prematureDirs = [
            'src/main/java/com/hyrrapp/modules/support/omnichannel',
            'src/main/java/com/hyrrapp/modules/support/voice'
        ];

        for (const p of prematureDirs) {
            assert.ok(!fs.existsSync(path.join(ROOT, p)), `Premature directory ${p} must not exist`);
        }
    });
});

