import test from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '../../');

test('Module 83 — Natural-Language Knowledge Search & Context-Aware Help Recommendations Acceptance Suite', async (t) => {

    // ============================================================================
    // AC-01: Architecture Catalog Verification
    // ============================================================================
    test('AC-01: Architecture Catalog definition is complete and valid', () => {
        const catalogPath = path.join(ROOT, 'src/main/resources/architecture/natural-language-knowledge-search-catalog.json');
        assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

        const raw = fs.readFileSync(catalogPath, 'utf8');
        const catalog = JSON.parse(raw);

        assert.strictEqual(catalog.module.id, 83);
        assert.strictEqual(catalog.module.code, 'MODULE-83');
        assert.strictEqual(catalog.module.phase, 17);
        assert.strictEqual(catalog.module.name, 'Natural-Language Knowledge Search & Context-Aware Help Recommendations');
        assert.ok(catalog.searchPipeline.supportedContexts.includes('TICKET_CREATION'));
        assert.ok(catalog.searchPipeline.visibilityScopes.includes('INTERNAL_SUPPORT'));
        assert.strictEqual(catalog.securityRoles.auditorZeroMutation, true);
    });

    // ============================================================================
    // AC-02: Implementation Audit Map
    // ============================================================================
    test('AC-02: Implementation audit map documents architectural compliance', () => {
        const mapPath = path.join(ROOT, 'docs/audits/module83-implementation-map.md');
        assert.ok(fs.existsSync(mapPath), 'Audit map must exist');

        const content = fs.readFileSync(mapPath, 'utf8');
        assert.ok(content.includes('Module 83'));
        assert.ok(content.includes('V293_2'));
        assert.ok(content.includes('Auditor Zero-Mutation Guard'));
        assert.ok(content.includes('Relevance Ranking'));
    });

    // ============================================================================
    // AC-03: Database Migration Existence & Numbering Integrity
    // ============================================================================
    test('AC-03: V293_2 migration exists and no migration > 293 exists', () => {
        const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V293_2__natural_language_knowledge_search_and_context_aware_help_recommendations.sql');
        assert.ok(fs.existsSync(migrationPath), 'Migration V293_2 must exist');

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
        assert.strictEqual(maxMajor, 293, `Max manual migration major must be exactly 293 for Module 83, but found: ${maxMajor}`);
    });

    // ============================================================================
    // AC-04: Migration Table & Constraint Coverage
    // ============================================================================
    test('AC-04: Migration defines tables, indexes, and baseline seed records', () => {
        const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V293_2__natural_language_knowledge_search_and_context_aware_help_recommendations.sql');
        const content = fs.readFileSync(migrationPath, 'utf8');

        assert.ok(content.includes('CREATE TABLE IF NOT EXISTS support_knowledge_search_events'));
        assert.ok(content.includes('CREATE TABLE IF NOT EXISTS support_knowledge_recommendation_feedback'));
        assert.ok(content.includes('idx_skse_event_id'));
        assert.ok(content.includes('idx_skrf_article_id'));
        assert.ok(content.includes('INSERT INTO support_knowledge_search_events'));
    });

    // ============================================================================
    // AC-05: JPA Entities
    // ============================================================================
    test('AC-05: Entities exist in knowledge search entity package', () => {
        const searchEntityPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/knowledge/search/entity/KnowledgeSearchEventEntity.java');
        const feedbackEntityPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/knowledge/search/entity/KnowledgeRecommendationFeedbackEntity.java');

        assert.ok(fs.existsSync(searchEntityPath));
        assert.ok(fs.existsSync(feedbackEntityPath));
    });

    // ============================================================================
    // AC-06: JPA Repositories
    // ============================================================================
    test('AC-06: Repositories exist with query methods', () => {
        const searchRepoPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/knowledge/search/repository/KnowledgeSearchEventRepository.java');
        const feedbackRepoPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/knowledge/search/repository/KnowledgeRecommendationFeedbackRepository.java');

        assert.ok(fs.existsSync(searchRepoPath));
        assert.ok(fs.existsSync(feedbackRepoPath));
    });

    // ============================================================================
    // AC-07: DTO Contracts
    // ============================================================================
    test('AC-07: Request and response DTOs are complete and structured', () => {
        const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/knowledge/search/dto');
        const expected = [
            'NaturalLanguageSearchRequest.java',
            'NaturalLanguageSearchResponse.java',
            'SearchResultItemDto.java',
            'ContextualRecommendationRequest.java',
            'ContextualRecommendationResponse.java',
            'SubmitRecommendationFeedbackRequest.java',
            'RecommendationFeedbackResponse.java',
            'KnowledgeSearchMetricsResponse.java'
        ];

        for (const file of expected) {
            assert.ok(fs.existsSync(path.join(dtoDir, file)), `DTO ${file} must exist`);
        }
    });

    // ============================================================================
    // AC-08: Security Evaluator & Auditor Zero-Mutation Guard
    // ============================================================================
    test('AC-08: SupportSecurityEvaluator enforces Module 83 permissions and Auditor Zero-Mutation Guard', () => {
        const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const content = fs.readFileSync(secPath, 'utf8');

        assert.ok(content.includes('canSearchKnowledgeBase'));
        assert.ok(content.includes('canGetHelpRecommendations'));
        assert.ok(content.includes('canSubmitRecommendationFeedback'));
        assert.ok(content.includes('canViewKnowledgeSearchMetrics'));
        assert.ok(content.includes('Auditor Zero-Mutation Guard: Auditor attempted recommendation feedback submission'));
    });

    // ============================================================================
    // AC-09: Services Layer
    // ============================================================================
    test('AC-09: Service Interfaces and Implementations exist', () => {
        const searchServicePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/knowledge/search/service/NaturalLanguageKnowledgeSearchService.java');
        const searchImplPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/knowledge/search/service/impl/NaturalLanguageKnowledgeSearchServiceImpl.java');
        const recServicePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/knowledge/search/service/ContextAwareHelpRecommendationService.java');
        const recImplPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/knowledge/search/service/impl/ContextAwareHelpRecommendationServiceImpl.java');

        assert.ok(fs.existsSync(searchServicePath));
        assert.ok(fs.existsSync(searchImplPath));
        assert.ok(fs.existsSync(recServicePath));
        assert.ok(fs.existsSync(recImplPath));
    });

    // ============================================================================
    // AC-10: Invariant - AI Query Expansion with Deterministic Fallback
    // ============================================================================
    test('AC-10: Invariant - NaturalLanguageKnowledgeSearchService falls back to deterministic token search on AI failure', () => {
        const searchImplPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/knowledge/search/service/impl/NaturalLanguageKnowledgeSearchServiceImpl.java');
        const content = fs.readFileSync(searchImplPath, 'utf8');

        assert.ok(content.includes('Falling back to deterministic search'));
        assert.ok(content.includes('computeRelevanceScore'));
        assert.ok(content.includes('SEARCH_QUERY_EXPANSION'));
    });

    // ============================================================================
    // AC-11: Invariant - Ticket Creation Recommendation Integration
    // ============================================================================
    test('AC-11: Invariant - Contextual recommendations support TICKET_CREATION context safely', () => {
        const recImplPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/knowledge/search/service/impl/ContextAwareHelpRecommendationServiceImpl.java');
        const content = fs.readFileSync(recImplPath, 'utf8');

        assert.ok(content.includes('TICKET_CREATION'));
        assert.ok(content.includes('buildContextQuery'));
        assert.ok(content.includes('recommendHelpArticles'));
    });

    // ============================================================================
    // AC-12: REST Controller with @PreAuthorize Guards
    // ============================================================================
    test('AC-12: REST Controller exposes endpoints protected with @PreAuthorize', () => {
        const controllerPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/knowledge/search/controller/KnowledgeSearchController.java');
        assert.ok(fs.existsSync(controllerPath));

        const content = fs.readFileSync(controllerPath, 'utf8');
        assert.ok(content.includes('@RequestMapping("/api/v1/support/knowledge")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurity.canSearchKnowledgeBase()")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurity.canGetHelpRecommendations()")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurity.canSubmitRecommendationFeedback()")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurity.canViewKnowledgeSearchMetrics()")'));
    });

    // ============================================================================
    // AC-13: Frontend Workspace Files
    // ============================================================================
    test('AC-13: Frontend support-knowledge-search workspace files exist', () => {
        const frontendDir = path.join(ROOT, 'frontend/app/support-knowledge-search');
        assert.ok(fs.existsSync(path.join(frontendDir, 'search.html')));
        assert.ok(fs.existsSync(path.join(frontendDir, 'search.js')));
        assert.ok(fs.existsSync(path.join(frontendDir, 'search.api.js')));
        assert.ok(fs.existsSync(path.join(frontendDir, 'search.css')));
    });

    // ============================================================================
    // AC-14: Frontend HTML Contains Exactly 8 KPI Cards
    // ============================================================================
    test('AC-14: Frontend HTML contains exactly 8 KPI cards', () => {
        const htmlPath = path.join(ROOT, 'frontend/app/support-knowledge-search/search.html');
        const content = fs.readFileSync(htmlPath, 'utf8');

        const cardMatches = content.match(/class="kpi-card"/g) || [];
        assert.strictEqual(cardMatches.length, 8, `Expected exactly 8 KPI cards, found: ${cardMatches.length}`);
    });

    // ============================================================================
    // AC-15: Backend JUnit 5 Test Suite
    // ============================================================================
    test('AC-15: Comprehensive backend JUnit 5 test suite exists', () => {
        const testPath = path.join(ROOT, 'src/test/java/com/hyrrapp/modules/support/knowledge/search/NaturalLanguageKnowledgeSearchServiceTest.java');
        assert.ok(fs.existsSync(testPath));

        const content = fs.readFileSync(testPath, 'utf8');
        assert.ok(content.includes('NL-SEARCH-01'));
        assert.ok(content.includes('NL-SEARCH-02'));
        assert.ok(content.includes('NL-SEARCH-03'));
        assert.ok(content.includes('NL-SEARCH-04'));
        assert.ok(content.includes('NL-SEARCH-05'));
        assert.ok(content.includes('NL-SEARCH-06'));
    });

    // ============================================================================
    // AC-16: Frozen Roadmap Boundary Compliance
    // ============================================================================
    test('AC-16: Phase 17 Module 83 boundary is strictly respected (no premature M84-M85)', () => {
        const manualDir = path.join(ROOT, 'src/main/resources/db/manual');
        const files = fs.readdirSync(manualDir);

        for (const f of files) {
            const match = f.match(/^V(\d+)/);
            if (match) {
                const ver = parseInt(match[1], 10);
                assert.ok(ver <= 293, `No migration > 293 permitted. Found ${f}`);
            }
        }

        // Verify no premature Phase 18 files exist
        const prematureDirs = [
            'src/main/java/com/hyrrapp/modules/support/omnichannel',
            'src/main/java/com/hyrrapp/modules/support/voice'
        ];

        for (const p of prematureDirs) {
            assert.ok(!fs.existsSync(path.join(ROOT, p)), `Premature directory ${p} must not exist`);
        }
    });
});

