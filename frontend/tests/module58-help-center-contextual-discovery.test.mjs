import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();
const CATALOG_PATH = path.join(ROOT_DIR, 'src/main/resources/architecture/help-center-contextual-discovery-catalog.json');
const MIGRATION_PATH = path.join(ROOT_DIR, 'src/main/resources/db/manual/V269_1__support_help_center_and_contextual_discovery.sql');

const MAP_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/entity/SupportKnowledgeContextMappingEntity.java');
const MAP_REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/repository/SupportKnowledgeContextMappingRepository.java');

const DTO_CTX_MAP_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/dto/ContextMappingDto.java');
const DTO_CREATE_MAP_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/dto/CreateContextMappingRequest.java');
const DTO_UPDATE_MAP_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/dto/UpdateContextMappingRequest.java');
const DTO_MATCH_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/dto/ContextualArticleMatchDto.java');
const DTO_DISCOVERY_RESP_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/dto/ContextualDiscoveryResponseDto.java');
const DTO_LANDING_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/dto/HelpCenterLandingDto.java');

const SEC_EVALUATOR_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
const SERVICE_IFACE_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/service/ContextualKnowledgeDiscoveryService.java');
const SERVICE_IMPL_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/service/impl/ContextualKnowledgeDiscoveryServiceImpl.java');
const DISCOVERY_CONTROLLER_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/controller/HelpCenterDiscoveryController.java');
const ADMIN_CONTROLLER_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/controller/ContextMappingAdminController.java');

const HTML_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.html');
const API_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
const DASHBOARD_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');

test('AC-01: Architecture Catalog Specification for Module 58', () => {
    assert.ok(fs.existsSync(CATALOG_PATH), 'Catalog JSON must exist');
    const catalog = JSON.parse(fs.readFileSync(CATALOG_PATH, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_58');
    assert.equal(catalog.phase, 'PHASE_12_KNOWLEDGE_BASE_AND_SELF_SERVICE');
    assert.ok(Array.isArray(catalog.capabilities));
    assert.ok(catalog.capabilities.includes('ROLE_SPECIFIC_HELP_CENTER'));
    assert.ok(catalog.capabilities.includes('CONTEXTUAL_KNOWLEDGE_DISCOVERY'));
    assert.ok(catalog.capabilities.includes('APPLICATION_CONTEXT_ALLOWLIST'));
    assert.ok(catalog.capabilities.includes('DETERMINISTIC_RELEVANCE_RANKING'));
    assert.ok(catalog.capabilities.includes('CONTEXT_MAPPING_ADMINISTRATION'));
    assert.ok(catalog.capabilities.includes('PERMISSION_AWARE_ARTICLE_RETRIEVAL'));
    assert.ok(catalog.supportedContexts.includes('USER_PROFILE'));
    assert.ok(catalog.supportedContexts.includes('SUPPORT_TICKET'));
    assert.ok(catalog.supportedContexts.includes('BILLING_WORKSPACE'));
    assert.ok(catalog.invariants.some(i => i.includes('TRUSTED_SERVER_IDENTITY_GUARD')));
    assert.ok(catalog.invariants.some(i => i.includes('PUBLISHED_ONLY_DISCOVERY')));
    assert.ok(catalog.invariants.some(i => i.includes('ALLOWLISTED_CONTEXT_RESTRICTION')));
    assert.ok(catalog.invariants.some(i => i.includes('DETERMINISTIC_RELEVANCE_RANKING')));
    assert.ok(catalog.invariants.some(i => i.includes('AUDITOR_ZERO_MUTATION_GUARD')));
});

test('AC-02: Database Schema & Migration V269_1', () => {
    assert.ok(fs.existsSync(MIGRATION_PATH), 'V269_1 migration must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_knowledge_context_mappings'));
    assert.ok(sql.includes('mapping_id VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('context_id VARCHAR(64) NOT NULL'));
    assert.ok(sql.includes('article_id VARCHAR(64) NOT NULL'));
    assert.ok(sql.includes('priority_weight INT NOT NULL DEFAULT 50'));
    assert.ok(sql.includes('is_active BOOLEAN NOT NULL DEFAULT TRUE'));
    assert.ok(sql.includes('MAP-CTX-AUTH-01'));
    assert.ok(sql.includes('MAP-CTX-BILL-01'));
    assert.ok(sql.includes('MAP-CTX-SOP-01'));
    assert.ok(sql.includes('MAP-CTX-TNS-01'));
    assert.ok(sql.includes('MAP-CTX-KNOW-01'));
});

test('AC-03: Context Mapping Entity & Integrity Constraints', () => {
    assert.ok(fs.existsSync(MAP_ENTITY_PATH), 'Context Mapping Entity must exist');
    const code = fs.readFileSync(MAP_ENTITY_PATH, 'utf8');
    assert.ok(code.includes('@Entity'));
    assert.ok(code.includes('name = "support_knowledge_context_mappings"'));
    assert.ok(code.includes('mappingId'));
    assert.ok(code.includes('contextId'));
    assert.ok(code.includes('articleId'));
    assert.ok(code.includes('priorityWeight'));
    assert.ok(code.includes('active'));
    assert.ok(code.includes('version'));
});

test('AC-04: Context Mapping Repository Interface', () => {
    assert.ok(fs.existsSync(MAP_REPO_PATH), 'Context Mapping Repository must exist');
    const code = fs.readFileSync(MAP_REPO_PATH, 'utf8');
    assert.ok(code.includes('interface SupportKnowledgeContextMappingRepository'));
    assert.ok(code.includes('findByMappingId'));
    assert.ok(code.includes('findByContextIdAndActiveTrueOrderByPriorityWeightDesc'));
    assert.ok(code.includes('existsByMappingId'));
});

test('AC-05: DTOs Definition & Request Validation', () => {
    assert.ok(fs.existsSync(DTO_CTX_MAP_PATH));
    assert.ok(fs.existsSync(DTO_CREATE_MAP_PATH));
    assert.ok(fs.existsSync(DTO_UPDATE_MAP_PATH));
    assert.ok(fs.existsSync(DTO_MATCH_PATH));
    assert.ok(fs.existsSync(DTO_DISCOVERY_RESP_PATH));
    assert.ok(fs.existsSync(DTO_LANDING_PATH));

    const createReq = fs.readFileSync(DTO_CREATE_MAP_PATH, 'utf8');
    assert.ok(createReq.includes('@NotBlank'));
    assert.ok(createReq.includes('@Min(value = 1'));
    assert.ok(createReq.includes('@Max(value = 100'));

    const updateReq = fs.readFileSync(DTO_UPDATE_MAP_PATH, 'utf8');
    assert.ok(updateReq.includes('@Min(value = 1'));
    assert.ok(updateReq.includes('@Max(value = 100'));
});

test('AC-06: Security Evaluator & Auditor Zero-Mutation Guard', () => {
    assert.ok(fs.existsSync(SEC_EVALUATOR_PATH), 'SupportSecurityEvaluator must exist');
    const code = fs.readFileSync(SEC_EVALUATOR_PATH, 'utf8');
    assert.ok(code.includes('canManageContextMappings()'));
    assert.ok(code.includes('isAuditorOnly(principal)'));
    assert.ok(code.includes('Auditor Zero-Mutation Guard'));
});

test('AC-07: Contextual Discovery Service Interface Contract', () => {
    assert.ok(fs.existsSync(SERVICE_IFACE_PATH), 'ContextualKnowledgeDiscoveryService must exist');
    const code = fs.readFileSync(SERVICE_IFACE_PATH, 'utf8');
    assert.ok(code.includes('HelpCenterLandingDto getHelpCenterLanding(UserPrincipal user)'));
    assert.ok(code.includes('ContextualDiscoveryResponseDto discoverContextualArticles(String contextId, String topic, String categoryId, Integer limit, UserPrincipal user)'));
    assert.ok(code.includes('Page<KnowledgeArticleDto> getRoleRelevantArticles(String requestedRole, Pageable pageable, UserPrincipal user)'));
    assert.ok(code.includes('Page<KnowledgeArticleDto> searchHelpArticles(String query, String categoryId, Pageable pageable, UserPrincipal user)'));
    assert.ok(code.includes('Set<String> getSupportedContexts()'));
    assert.ok(code.includes('List<ContextMappingDto> listContextMappings(String contextId, Boolean activeOnly)'));
    assert.ok(code.includes('ContextMappingDto createContextMapping(CreateContextMappingRequest request, String actorName)'));
    assert.ok(code.includes('ContextMappingDto updateContextMapping(String mappingId, UpdateContextMappingRequest request, String actorName)'));
    assert.ok(code.includes('ContextMappingDto updateContextMappingStatus(String mappingId, boolean active, String actorName)'));
    assert.ok(code.includes('void deleteContextMapping(String mappingId, String actorName)'));
});

test('AC-08: Application Context Allowlist Validation', () => {
    assert.ok(fs.existsSync(SERVICE_IMPL_PATH), 'ServiceImpl must exist');
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('SUPPORTED_CONTEXTS'));
    assert.ok(code.includes('USER_PROFILE'));
    assert.ok(code.includes('SUPPORT_TICKET'));
    assert.ok(code.includes('BILLING_WORKSPACE'));
    assert.ok(code.includes('KNOWLEDGE_MANAGEMENT'));
    assert.ok(code.includes('BadRequestException("Unsupported application context'));
});

test('AC-09: Context-to-Article Mapping Resolution', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('mappingRepository.findByContextIdAndActiveTrueOrderByPriorityWeightDesc(validContext)'));
    assert.ok(code.includes('matchesByArticleId'));
});

test('AC-10: Deterministic Relevance Ranking & Scoring Rules', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('int score = mapping.getPriorityWeight()'));
    assert.ok(code.includes('score += 20'));
    assert.ok(code.includes('score += 15')); // title match
    assert.ok(code.includes('score += 10')); // summary match
    assert.ok(code.includes('score += 10')); // category match
    assert.ok(code.includes('Math.min(100, Math.max(1, score))'));
});

test('AC-11: Duplicate Result Deduplication', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('matchesByArticleId'));
    assert.ok(code.includes('matchesByArticleId.get(article.getArticleId()).getRelevanceScore() < score'));
});

test('AC-12: Fallback Discovery Mechanism', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('.isFallback(false)'));
    assert.ok(code.includes('FALLBACK_DISCOVERY'));
    assert.ok(code.includes('searchPublishedForReaderWithCategory'));
});

test('AC-13: Centralized Help Center Landing Assembly', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('getHelpCenterLanding'));
    assert.ok(code.includes('.userRole(primaryRole)'));
    assert.ok(code.includes('.categories(categories)'));
    assert.ok(code.includes('.recommendedArticles(recommendedArticles)'));
    assert.ok(code.includes('SUPPORTED_CONTEXTS'));
});

test('AC-14: Role-Specific Discovery & Server Identity Derivation', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('resolvePrimaryRole(user)'));
    assert.ok(code.includes('determineAllowedVisibilities(primaryRole)'));
});

test('AC-15: Audience Visibility & Published-State Filtering', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('"PUBLISHED".equalsIgnoreCase(article.getLifecycleState())'));
    assert.ok(code.includes('allowedVisibilities.contains(article.getVisibilityScope())'));
    assert.ok(code.includes('determineAllowedVisibilities'));
});

test('AC-16: Safe Search Integration', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('searchHelpArticles'));
    assert.ok(code.includes('searchPublishedForReader'));
    assert.ok(code.includes('searchPublishedForReaderWithCategory'));
});

test('AC-17: Help Center & Discovery REST Controllers', () => {
    assert.ok(fs.existsSync(DISCOVERY_CONTROLLER_PATH), 'Discovery Controller must exist');
    assert.ok(fs.existsSync(ADMIN_CONTROLLER_PATH), 'Admin Controller must exist');

    const discCode = fs.readFileSync(DISCOVERY_CONTROLLER_PATH, 'utf8');
    assert.ok(discCode.includes('@RequestMapping("/api/v1/support/knowledge")'));
    assert.ok(discCode.includes('@GetMapping("/help-center")'));
    assert.ok(discCode.includes('@GetMapping("/contextual")'));
    assert.ok(discCode.includes('@GetMapping("/role-relevant")'));
    assert.ok(discCode.includes('@GetMapping("/help-search")'));
    assert.ok(discCode.includes('@GetMapping("/contexts")'));

    const adminCode = fs.readFileSync(ADMIN_CONTROLLER_PATH, 'utf8');
    assert.ok(adminCode.includes('@RequestMapping("/api/v1/support/admin/knowledge/context-mappings")'));
    assert.ok(adminCode.includes('@PreAuthorize("@supportSecurity.canManageContextMappings()")'));
    assert.ok(adminCode.includes('@PostMapping'));
    assert.ok(adminCode.includes('@PutMapping("/{mappingId}")'));
    assert.ok(adminCode.includes('@PatchMapping("/{mappingId}/status")'));
    assert.ok(adminCode.includes('@DeleteMapping("/{mappingId}")'));
});

test('AC-18: Frontend UI Controls & Contextual Help Drawer', () => {
    assert.ok(fs.existsSync(HTML_PATH), 'dashboard.html must exist');
    const html = fs.readFileSync(HTML_PATH, 'utf8');
    assert.ok(html.includes('id="kb-subtab-context-mappings"'));
    assert.ok(html.includes('id="btn-open-context-help"'));
    assert.ok(html.includes('id="kb-view-context-mappings"'));
    assert.ok(html.includes('id="kb-context-mappings-container"'));
    assert.ok(html.includes('id="form-kb-context-mapping"'));
    assert.ok(html.includes('id="btn-kb-save-mapping"'));
    assert.ok(html.includes('id="btn-kb-delete-mapping"'));
    assert.ok(html.includes('id="drawer-contextual-help"'));
    assert.ok(html.includes('id="select-context-help-target"'));
    assert.ok(html.includes('id="input-context-help-topic"'));
    assert.ok(html.includes('id="btn-trigger-context-discovery"'));
    assert.ok(html.includes('id="context-help-results-container"'));
});

test('AC-19: Frontend API Client Layer Verification', () => {
    assert.ok(fs.existsSync(API_JS_PATH), 'dashboard.api.js must exist');
    const js = fs.readFileSync(API_JS_PATH, 'utf8');
    assert.ok(js.includes('getHelpCenterLanding'));
    assert.ok(js.includes('getContextualArticles'));
    assert.ok(js.includes('getRoleRelevantArticles'));
    assert.ok(js.includes('searchHelpArticles'));
    assert.ok(js.includes('getSupportedHelpContexts'));
    assert.ok(js.includes('getContextMappings'));
    assert.ok(js.includes('getContextMappingDetail'));
    assert.ok(js.includes('createContextMapping'));
    assert.ok(js.includes('updateContextMapping'));
    assert.ok(js.includes('updateContextMappingStatus'));
    assert.ok(js.includes('deleteContextMapping'));
});

test('AC-20: Frontend Event Controller & Auditor Mutation Guard', () => {
    assert.ok(fs.existsSync(DASHBOARD_JS_PATH), 'dashboard.js must exist');
    const js = fs.readFileSync(DASHBOARD_JS_PATH, 'utf8');
    assert.ok(js.includes('kb-subtab-context-mappings'));
    assert.ok(js.includes('loadKbContextMappings'));
    assert.ok(js.includes('selectContextMappingForEdit'));
    assert.ok(js.includes('resetKbContextMappingForm'));
    assert.ok(js.includes('saveKbContextMappingAction'));
    assert.ok(js.includes('deleteKbContextMappingAction'));
    assert.ok(js.includes('toggleKbContextMappingStatusAction'));
    assert.ok(js.includes('openContextualHelpDrawer'));
    assert.ok(js.includes('closeContextualHelpDrawer'));
    assert.ok(js.includes('loadContextualHelpArticles'));
    assert.ok(js.includes('openArticleReaderFromContextHelp'));
    assert.ok(js.includes('isQualityAuditor()'));
    assert.ok(js.includes('Auditor Zero-Mutation Guard enforced'));
});
