import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const ROOT_DIR = process.cwd();
const CATALOG_PATH = path.join(ROOT_DIR, 'src/main/resources/architecture/knowledge-base-article-lifecycle-catalog.json');
const MIGRATION_PATH = path.join(ROOT_DIR, 'src/main/resources/db/manual/V267_1__support_knowledge_base_service_and_article_lifecycle.sql');
const ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/entity/SupportKnowledgeArticleEntity.java');
const REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/repository/SupportKnowledgeArticleRepository.java');
const SEC_EVALUATOR_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
const SANITIZER_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/service/KnowledgeContentSanitizer.java');
const SERVICE_IFACE_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/service/KnowledgeBaseService.java');
const SERVICE_IMPL_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/service/impl/KnowledgeBaseServiceImpl.java');
const READER_CTRL_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/controller/KnowledgeReaderController.java');
const ADMIN_CTRL_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/controller/KnowledgeAdminController.java');

const API_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
const DASHBOARD_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');

test('AC-01: Architecture Catalog Specification for Module 56', () => {
    assert.ok(fs.existsSync(CATALOG_PATH), 'Catalog JSON must exist');
    const catalog = JSON.parse(fs.readFileSync(CATALOG_PATH, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_56');
    assert.equal(catalog.phase, 'PHASE_12_KNOWLEDGE_BASE_AND_SELF_SERVICE');
    assert.ok(Array.isArray(catalog.articleTypes));
    assert.ok(catalog.articleTypes.includes('GENERAL_GUIDE'));
    assert.ok(catalog.articleTypes.includes('FAQ'));
    assert.ok(catalog.articleTypes.includes('TROUBLESHOOTING_GUIDE'));
    assert.ok(catalog.lifecycleStates.includes('DRAFT'));
    assert.ok(catalog.lifecycleStates.includes('PUBLISHED'));
    assert.ok(catalog.lifecycleStates.includes('UNPUBLISHED'));
    assert.ok(catalog.lifecycleStates.includes('ARCHIVED'));
    assert.ok(catalog.visibilityScopes.includes('PUBLIC'));
    assert.ok(catalog.visibilityScopes.includes('INTERNAL_SUPPORT'));
    assert.ok(catalog.invariants.some(i => i.includes('AUDITOR_ZERO_MUTATION_GUARD')));
    assert.ok(catalog.invariants.some(i => i.includes('MODULE_57_BOUNDARY_PRESERVATION')));
});

test('AC-02: Database Schema & Migration V267_1', () => {
    assert.ok(fs.existsSync(MIGRATION_PATH), 'V267_1 migration must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_knowledge_articles'));
    assert.ok(sql.includes('article_id VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('slug VARCHAR(192) NOT NULL UNIQUE'));
    assert.ok(sql.includes('lifecycle_state VARCHAR(32) NOT NULL DEFAULT \'DRAFT\''));
    assert.ok(sql.includes('visibility_scope VARCHAR(32) NOT NULL DEFAULT \'INTERNAL_SUPPORT\''));
    assert.ok(sql.includes('ART-AUTH-RESET-01'));
    assert.ok(sql.includes('ART-BILL-INVOICE-01'));
    assert.ok(sql.includes('ART-SOP-ESCALATE-01'));
    assert.ok(sql.includes('ART-TNS-FRAUD-01'));
});

test('AC-03: Knowledge Article Entity & Constraints', () => {
    assert.ok(fs.existsSync(ENTITY_PATH), 'SupportKnowledgeArticleEntity must exist');
    const code = fs.readFileSync(ENTITY_PATH, 'utf8');
    assert.ok(code.includes('@Table('));
    assert.ok(code.includes('name = "support_knowledge_articles"'));
    assert.ok(code.includes('String articleId'));
    assert.ok(code.includes('String slug'));
    assert.ok(code.includes('String lifecycleState'));
    assert.ok(code.includes('String visibilityScope'));
    assert.ok(code.includes('@Version'));
    assert.ok(code.includes('Long version'));
});

test('AC-04: Knowledge Article Repository Interface', () => {
    assert.ok(fs.existsSync(REPO_PATH), 'SupportKnowledgeArticleRepository must exist');
    const code = fs.readFileSync(REPO_PATH, 'utf8');
    assert.ok(code.includes('findByArticleId'));
    assert.ok(code.includes('findBySlug'));
    assert.ok(code.includes('searchPublishedForReader'));
    assert.ok(code.includes('searchArticles'));
});

test('AC-05: DTOs Definition & Request Validation', () => {
    const dtoDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'KnowledgeArticleDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateKnowledgeArticleRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'UpdateKnowledgeArticleRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'KnowledgeBaseOverviewDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ArticleLifecycleOperationResultDto.java')));
});

test('AC-06: Security Evaluator & Auditor Zero-Mutation Guard', () => {
    assert.ok(fs.existsSync(SEC_EVALUATOR_PATH), 'SupportSecurityEvaluator must exist');
    const code = fs.readFileSync(SEC_EVALUATOR_PATH, 'utf8');
    assert.ok(code.includes('canReadKnowledgeArticles()'));
    assert.ok(code.includes('canManageKnowledgeArticles()'));
    assert.ok(code.includes('canPublishKnowledgeArticles()'));
    assert.ok(code.includes('if (isAuditorOnly(principal)) {'));
    assert.ok(code.includes('ROLE_KNOWLEDGE_BASE_MANAGER'));
});

test('AC-07: Content Sanitization & Read-Time Calculation', () => {
    assert.ok(fs.existsSync(SANITIZER_PATH), 'KnowledgeContentSanitizer must exist');
    const code = fs.readFileSync(SANITIZER_PATH, 'utf8');
    assert.ok(code.includes('sanitizeHtml'));
    assert.ok(code.includes('calculateEstimatedReadTime'));
    assert.ok(code.includes('SCRIPT_TAG_PATTERN'));
    assert.ok(code.includes('IFRAME_PATTERN'));
});

test('AC-08: Knowledge Base Service Contract', () => {
    assert.ok(fs.existsSync(SERVICE_IFACE_PATH), 'KnowledgeBaseService interface must exist');
    const code = fs.readFileSync(SERVICE_IFACE_PATH, 'utf8');
    assert.ok(code.includes('getOverview'));
    assert.ok(code.includes('searchPublishedArticles'));
    assert.ok(code.includes('getPublishedArticleBySlug'));
    assert.ok(code.includes('getPublishedArticleById'));
    assert.ok(code.includes('listManagementArticles'));
    assert.ok(code.includes('createArticle'));
    assert.ok(code.includes('updateArticle'));
    assert.ok(code.includes('publishArticle'));
    assert.ok(code.includes('unpublishArticle'));
    assert.ok(code.includes('archiveArticle'));
});

test('AC-09: Article Lifecycle State Transitions & Validation', () => {
    assert.ok(fs.existsSync(SERVICE_IMPL_PATH), 'KnowledgeBaseServiceImpl must exist');
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('entity.setLifecycleState("PUBLISHED");'));
    assert.ok(code.includes('entity.setLifecycleState("UNPUBLISHED");'));
    assert.ok(code.includes('entity.setLifecycleState("ARCHIVED");'));
    assert.ok(code.includes('Cannot directly publish archived article'));
    assert.ok(code.includes('Only published articles can be unpublished'));
});

test('AC-10: Optimistic Concurrency Control (Version Guard)', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('HttpStatus.CONFLICT'));
    assert.ok(code.includes('request.getExpectedVersion()'));
    assert.ok(code.includes('Knowledge article has been modified by another user'));
});

test('AC-11: Visibility Scoping & Audience Isolation', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('determineAllowedVisibilities'));
    assert.ok(code.includes('PUBLIC'));
    assert.ok(code.includes('AUTHENTICATED_CUSTOMERS'));
    assert.ok(code.includes('INTERNAL_SUPPORT'));
    assert.ok(code.includes('RESTRICTED_SPECIALISTS'));
});

test('AC-12: Reader-Facing REST Controller Verification', () => {
    assert.ok(fs.existsSync(READER_CTRL_PATH), 'KnowledgeReaderController must exist');
    const code = fs.readFileSync(READER_CTRL_PATH, 'utf8');
    assert.ok(code.includes('@RequestMapping("/api/v1/support/knowledge/articles")'));
    assert.ok(code.includes('listPublishedArticles'));
    assert.ok(code.includes('getPublishedArticle'));
});

test('AC-13: Management REST Controller Verification', () => {
    assert.ok(fs.existsSync(ADMIN_CTRL_PATH), 'KnowledgeAdminController must exist');
    const code = fs.readFileSync(ADMIN_CTRL_PATH, 'utf8');
    assert.ok(code.includes('@RequestMapping("/api/v1/support/admin/knowledge/articles")'));
    assert.ok(code.includes('@PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")'));
    assert.ok(code.includes('@PreAuthorize("@supportSecurity.canManageKnowledgeArticles()")'));
    assert.ok(code.includes('@PreAuthorize("@supportSecurity.canPublishKnowledgeArticles()")'));
});

test('Module 56 React Support Surface, Routing & Auditor Zero-Mutation Guard', () => {
    assertSupportModuleReactSurface({ roles: ["support-quality-auditor","support-specialist"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});
