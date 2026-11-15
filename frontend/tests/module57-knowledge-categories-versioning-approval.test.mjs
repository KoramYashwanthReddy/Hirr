import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();
const CATALOG_PATH = path.join(ROOT_DIR, 'src/main/resources/architecture/knowledge-categories-versioning-approval-catalog.json');
const MIGRATION_PATH = path.join(ROOT_DIR, 'src/main/resources/db/manual/V268_1__support_knowledge_categories_versioning_and_approval.sql');

const CAT_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/entity/SupportKnowledgeCategoryEntity.java');
const REV_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/entity/SupportKnowledgeArticleRevisionEntity.java');
const APP_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/entity/SupportKnowledgeApprovalRequestEntity.java');

const CAT_REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/repository/SupportKnowledgeCategoryRepository.java');
const REV_REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/repository/SupportKnowledgeArticleRevisionRepository.java');
const APP_REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/repository/SupportKnowledgeApprovalRequestRepository.java');

const SEC_EVALUATOR_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
const SERVICE_IFACE_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/service/KnowledgeGovernanceService.java');
const SERVICE_IMPL_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/service/impl/KnowledgeGovernanceServiceImpl.java');
const CONTROLLER_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/controller/KnowledgeGovernanceController.java');

const HTML_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.html');
const API_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
const DASHBOARD_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');

test('AC-01: Architecture Catalog Specification for Module 57', () => {
    assert.ok(fs.existsSync(CATALOG_PATH), 'Catalog JSON must exist');
    const catalog = JSON.parse(fs.readFileSync(CATALOG_PATH, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_57');
    assert.equal(catalog.phase, 'PHASE_12_KNOWLEDGE_BASE_AND_SELF_SERVICE');
    assert.ok(Array.isArray(catalog.capabilities));
    assert.ok(catalog.capabilities.includes('KNOWLEDGE_CATEGORIES_HIERARCHY'));
    assert.ok(catalog.capabilities.includes('ARTICLE_VERSIONING_AND_REVISION_HISTORY'));
    assert.ok(catalog.capabilities.includes('PUBLISHING_APPROVAL_WORKFLOW'));
    assert.ok(catalog.approvalWorkflowStates.includes('PENDING_REVIEW'));
    assert.ok(catalog.approvalWorkflowStates.includes('APPROVED'));
    assert.ok(catalog.approvalWorkflowStates.includes('REJECTED'));
    assert.ok(catalog.approvalWorkflowStates.includes('WITHDRAWN'));
    assert.ok(catalog.invariants.some(i => i.includes('AUDITOR_ZERO_MUTATION_GUARD')));
    assert.ok(catalog.invariants.some(i => i.includes('SEPARATION_OF_DUTIES')));
    assert.ok(catalog.invariants.some(i => i.includes('CYCLE_FREE_CATEGORY_HIERARCHY')));
});

test('AC-02: Database Schema & Migration V268_1', () => {
    assert.ok(fs.existsSync(MIGRATION_PATH), 'V268_1 migration must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_knowledge_categories'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_knowledge_article_revisions'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_knowledge_approval_requests'));
    assert.ok(sql.includes('category_id VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('revision_number INT NOT NULL'));
    assert.ok(sql.includes('workflow_state VARCHAR(32) NOT NULL DEFAULT \'PENDING_REVIEW\''));
    assert.ok(sql.includes('rejection_reason TEXT'));
    assert.ok(sql.includes('CAT-AUTH'));
    assert.ok(sql.includes('CAT-BILLING'));
    assert.ok(sql.includes('CAT-SOP'));
    assert.ok(sql.includes('CAT-TRUST'));
});

test('AC-03: Knowledge Category Entity & Repository', () => {
    assert.ok(fs.existsSync(CAT_ENTITY_PATH), 'SupportKnowledgeCategoryEntity must exist');
    const entityCode = fs.readFileSync(CAT_ENTITY_PATH, 'utf8');
    assert.ok(entityCode.includes('support_knowledge_categories'));
    assert.ok(entityCode.includes('String categoryId'));
    assert.ok(entityCode.includes('String parentCategoryId'));
    assert.ok(entityCode.includes('String status'));
    assert.ok(entityCode.includes('displayOrder'));

    assert.ok(fs.existsSync(CAT_REPO_PATH), 'SupportKnowledgeCategoryRepository must exist');
    const repoCode = fs.readFileSync(CAT_REPO_PATH, 'utf8');
    assert.ok(repoCode.includes('findByCategoryId'));
    assert.ok(repoCode.includes('findByParentCategoryId'));
    assert.ok(repoCode.includes('findAllByOrderByDisplayOrderAsc'));
});

test('AC-04: Article Revision Entity & Repository', () => {
    assert.ok(fs.existsSync(REV_ENTITY_PATH), 'SupportKnowledgeArticleRevisionEntity must exist');
    const entityCode = fs.readFileSync(REV_ENTITY_PATH, 'utf8');
    assert.ok(entityCode.includes('support_knowledge_article_revisions'));
    assert.ok(entityCode.includes('revisionNumber'));
    assert.ok(entityCode.includes('String articleId'));
    assert.ok(entityCode.includes('String title'));
    assert.ok(entityCode.includes('String content'));
    assert.ok(entityCode.includes('restoredFromRevision'));

    assert.ok(fs.existsSync(REV_REPO_PATH), 'SupportKnowledgeArticleRevisionRepository must exist');
    const repoCode = fs.readFileSync(REV_REPO_PATH, 'utf8');
    assert.ok(repoCode.includes('findByArticleIdOrderByRevisionNumberDesc'));
    assert.ok(repoCode.includes('findByArticleIdAndRevisionNumber'));
    assert.ok(repoCode.includes('findTopByArticleIdOrderByRevisionNumberDesc'));
});

test('AC-05: Publishing Approval Request Entity & Repository', () => {
    assert.ok(fs.existsSync(APP_ENTITY_PATH), 'SupportKnowledgeApprovalRequestEntity must exist');
    const entityCode = fs.readFileSync(APP_ENTITY_PATH, 'utf8');
    assert.ok(entityCode.includes('support_knowledge_approval_requests'));
    assert.ok(entityCode.includes('String requestId'));
    assert.ok(entityCode.includes('String articleId'));
    assert.ok(entityCode.includes('revisionNumber'));
    assert.ok(entityCode.includes('String workflowState'));
    assert.ok(entityCode.includes('String requestingUserId'));
    assert.ok(entityCode.includes('String decisionMakerId'));
    assert.ok(entityCode.includes('String rejectionReason'));

    assert.ok(fs.existsSync(APP_REPO_PATH), 'SupportKnowledgeApprovalRequestRepository must exist');
    const repoCode = fs.readFileSync(APP_REPO_PATH, 'utf8');
    assert.ok(repoCode.includes('findByRequestId'));
    assert.ok(repoCode.includes('findByWorkflowState'));
    assert.ok(repoCode.includes('existsByArticleIdAndWorkflowState'));
});

test('AC-06: Data Transfer Objects (DTOs)', () => {
    const dtoDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'KnowledgeCategoryDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateKnowledgeCategoryRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'UpdateKnowledgeCategoryRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ArticleRevisionDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ArticleRevisionComparisonDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ArticleApprovalRequestDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SubmitApprovalRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ReviewDecisionRequest.java')));
});

test('AC-07: Knowledge Governance Service Interface Contract', () => {
    assert.ok(fs.existsSync(SERVICE_IFACE_PATH), 'KnowledgeGovernanceService must exist');
    const code = fs.readFileSync(SERVICE_IFACE_PATH, 'utf8');
    assert.ok(code.includes('listCategoriesTree'));
    assert.ok(code.includes('createCategory'));
    assert.ok(code.includes('updateCategory'));
    assert.ok(code.includes('recordRevision'));
    assert.ok(code.includes('listArticleRevisions'));
    assert.ok(code.includes('compareRevisions'));
    assert.ok(code.includes('restoreRevision'));
    assert.ok(code.includes('submitForApproval'));
    assert.ok(code.includes('approveRequest'));
    assert.ok(code.includes('rejectRequest'));
    assert.ok(code.includes('withdrawRequest'));
});

test('AC-08: Category Hierarchy & Cycle Prevention Engine', () => {
    assert.ok(fs.existsSync(SERVICE_IMPL_PATH), 'KnowledgeGovernanceServiceImpl must exist');
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('listCategoriesTree'));
    assert.ok(code.includes('buildTree'));
    assert.ok(code.includes('Circular reference detected') || code.includes('cyclic ancestor loop'));
});

test('AC-09: Article Revision Snapshot & History Tracking', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('recordRevision'));
    assert.ok(code.includes('findTopByArticleIdOrderByRevisionNumberDesc'));
    assert.ok(code.includes('revisionRepository.save'));
});

test('AC-10: Side-by-Side / Field Revision Diff Comparison', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('compareRevisions'));
    assert.ok(code.includes('titleChanged'));
    assert.ok(code.includes('summaryChanged'));
    assert.ok(code.includes('contentDiffLines') || code.includes('computeLineDiff'));
});

test('AC-11: Controlled Revision Restoration Engine', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('restoreRevision'));
    assert.ok(code.includes('restoredFromRevision'));
    assert.ok(code.includes('articleRepository.save'));
});

test('AC-12: Publishing Approval Workflow & Revision Pinning', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('submitForApproval'));
    assert.ok(code.includes('PENDING_REVIEW'));
    assert.ok(code.includes('revision.getRevisionId()'));
});

test('AC-13: Separation of Duties & Self-Approval Prevention', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('approveRequest'));
    // Ensures reviewer != requestor check
    assert.ok(code.includes('getRequestingUserId') && code.includes('reviewerId'));
    assert.ok(code.includes('Separation of duties') || code.includes('cannot approve their own'));
});

test('AC-14: Approval Decision & Atomic Publication Engine', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('approveRequest'));
    assert.ok(code.includes('APPROVED'));
    assert.ok(code.includes('PUBLISHED'));
    assert.ok(code.includes('article.setLifecycleState'));
});

test('AC-15: Rejection Handling & Structured Rationale Capture', () => {
    const code = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(code.includes('rejectRequest'));
    assert.ok(code.includes('REJECTED'));
    assert.ok(code.includes('rejectionReason') || code.includes('getRejectionReason'));
});

test('AC-16: Security Evaluator & Auditor Zero-Mutation Guard', () => {
    assert.ok(fs.existsSync(SEC_EVALUATOR_PATH), 'SupportSecurityEvaluator must exist');
    const code = fs.readFileSync(SEC_EVALUATOR_PATH, 'utf8');
    assert.ok(code.includes('canManageKnowledgeCategories'));
    assert.ok(code.includes('canReviewKnowledgeApprovals'));
    assert.ok(code.includes('ROLE_SUPPORT_QUALITY_AUDITOR'));
});

test('AC-17: REST Controller & Endpoint Governance', () => {
    assert.ok(fs.existsSync(CONTROLLER_PATH), 'KnowledgeGovernanceController must exist');
    const code = fs.readFileSync(CONTROLLER_PATH, 'utf8');
    assert.ok(code.includes('/api/v1/support/knowledge/categories'));
    assert.ok(code.includes('/api/v1/support/admin/knowledge/categories'));
    assert.ok(code.includes('/api/v1/support/admin/knowledge/articles/{articleId}/versions'));
    assert.ok(code.includes('/api/v1/support/admin/knowledge/articles/{articleId}/versions/compare'));
    assert.ok(code.includes('/api/v1/support/admin/knowledge/articles/{articleId}/versions/{revisionNumber}/restore'));
    assert.ok(code.includes('/api/v1/support/admin/knowledge/articles/{articleId}/approval-requests'));
    assert.ok(code.includes('/api/v1/support/admin/knowledge/approval-requests'));
    assert.ok(code.includes('/api/v1/support/admin/knowledge/approval-requests/{requestId}/approve'));
    assert.ok(code.includes('/api/v1/support/admin/knowledge/approval-requests/{requestId}/reject'));
    assert.ok(code.includes('/api/v1/support/admin/knowledge/approval-requests/{requestId}/withdraw'));
});

test('AC-18: Frontend UI Controls & Subtab Management', () => {
    assert.ok(fs.existsSync(HTML_PATH), 'dashboard.html must exist');
    const html = fs.readFileSync(HTML_PATH, 'utf8');
    assert.ok(html.includes('id="kb-subtab-categories"'));
    assert.ok(html.includes('id="kb-subtab-approvals"'));
    assert.ok(html.includes('id="kb-view-categories"'));
    assert.ok(html.includes('id="kb-view-approvals"'));
    assert.ok(html.includes('id="kb-versions-panel"'));
    assert.ok(html.includes('id="btn-kb-compare-revs"'));
    assert.ok(html.includes('id="kb-diff-panel"'));
    assert.ok(html.includes('id="modal-kb-approval-submit"'));
    assert.ok(html.includes('id="form-kb-category"'));
    assert.ok(html.includes('id="btn-kb-approve-request"'));
    assert.ok(html.includes('id="btn-kb-reject-request"'));
    assert.ok(html.includes('id="btn-kb-withdraw-request"'));
});

test('AC-19: Frontend API Client Layer', () => {
    assert.ok(fs.existsSync(API_JS_PATH), 'dashboard.api.js must exist');
    const code = fs.readFileSync(API_JS_PATH, 'utf8');
    assert.ok(code.includes('getReaderKnowledgeCategories'));
    assert.ok(code.includes('getAdminKnowledgeCategories'));
    assert.ok(code.includes('createKnowledgeCategory'));
    assert.ok(code.includes('updateKnowledgeCategory'));
    assert.ok(code.includes('getArticleRevisions'));
    assert.ok(code.includes('compareArticleRevisions'));
    assert.ok(code.includes('restoreArticleRevision'));
    assert.ok(code.includes('submitArticleApproval'));
    assert.ok(code.includes('getArticleApprovalRequests'));
    assert.ok(code.includes('approveArticleRequest'));
    assert.ok(code.includes('rejectArticleRequest'));
    assert.ok(code.includes('withdrawArticleRequest'));
});

test('AC-20: Frontend Event Controller & Auditor Zero-Mutation Guard', () => {
    assert.ok(fs.existsSync(DASHBOARD_JS_PATH), 'dashboard.js must exist');
    const code = fs.readFileSync(DASHBOARD_JS_PATH, 'utf8');
    assert.ok(code.includes('loadKnowledgeCategories'));
    assert.ok(code.includes('saveKnowledgeCategoryAction'));
    assert.ok(code.includes('loadArticleRevisions'));
    assert.ok(code.includes('restoreArticleRevisionAction'));
    assert.ok(code.includes('compareArticleRevisionsAction'));
    assert.ok(code.includes('submitApprovalAction'));
    assert.ok(code.includes('loadApprovalRequests'));
    assert.ok(code.includes('approveApprovalRequestAction'));
    assert.ok(code.includes('rejectApprovalRequestAction'));
    assert.ok(code.includes('withdrawApprovalRequestAction'));
    assert.ok(code.includes('isQualityAuditor()'));
});
