import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();
const CATALOG_PATH = path.join(ROOT_DIR, 'src/main/resources/architecture/knowledge-quality-auditing-catalog.json');
const MIGRATION_PATH = path.join(ROOT_DIR, 'src/main/resources/db/manual/V271_1__support_knowledge_quality_auditing_and_analytics.sql');

const FEEDBACK_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/entity/SupportKnowledgeArticleFeedbackEntity.java');
const AUDIT_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/entity/SupportKnowledgeQualityAuditEntity.java');
const FINDING_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/entity/SupportKnowledgeQualityFindingEntity.java');
const REVIEW_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/entity/SupportKnowledgeReviewScheduleEntity.java');
const GAP_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/entity/SupportKnowledgeContentGapEntity.java');
const ACTION_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/entity/SupportKnowledgeCorrectiveActionEntity.java');

const FEEDBACK_REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/repository/SupportKnowledgeArticleFeedbackRepository.java');
const AUDIT_REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/repository/SupportKnowledgeQualityAuditRepository.java');
const FINDING_REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/repository/SupportKnowledgeQualityFindingRepository.java');
const REVIEW_REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/repository/SupportKnowledgeReviewScheduleRepository.java');
const GAP_REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/repository/SupportKnowledgeContentGapRepository.java');
const ACTION_REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/repository/SupportKnowledgeCorrectiveActionRepository.java');

const DTO_DIR = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/dto');
const SEC_EVALUATOR_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
const SERVICE_IFACE_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/service/KnowledgeQualityService.java');
const SERVICE_IMPL_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/service/impl/KnowledgeQualityServiceImpl.java');
const PUBLIC_CONTROLLER_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/controller/KnowledgeFeedbackController.java');
const ADMIN_CONTROLLER_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/knowledge/quality/controller/KnowledgeQualityAdminController.java');

const HTML_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.html');
const API_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
const DASHBOARD_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');

test('AC-01: Architecture Catalog Specification for Module 60', () => {
    assert.ok(fs.existsSync(CATALOG_PATH), 'Catalog JSON must exist');
    const catalog = JSON.parse(fs.readFileSync(CATALOG_PATH, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_60');
    assert.equal(catalog.phase, 'PHASE_12_KNOWLEDGE_BASE_AND_SELF_SERVICE');
    assert.ok(Array.isArray(catalog.capabilities));
    assert.ok(catalog.capabilities.includes('ARTICLE_FEEDBACK_COLLECTION'));
    assert.ok(catalog.capabilities.includes('FEEDBACK_MODERATION_AND_TRIAGE'));
    assert.ok(catalog.capabilities.includes('KNOWLEDGE_QUALITY_AUDITING'));
    assert.ok(catalog.capabilities.includes('AUDIT_FINDINGS_MANAGEMENT'));
    assert.ok(catalog.capabilities.includes('REVIEW_SCHEDULING_AND_FRESHNESS'));
    assert.ok(catalog.capabilities.includes('TRANSPARENT_QUALITY_SCORING'));
    assert.ok(catalog.capabilities.includes('CONTENT_EFFECTIVENESS_ANALYTICS'));
    assert.ok(catalog.capabilities.includes('TROUBLESHOOTING_EFFECTIVENESS_MEASUREMENT'));
    assert.ok(catalog.capabilities.includes('CONTENT_GAP_DETECTION'));
    assert.ok(catalog.capabilities.includes('CORRECTIVE_ACTION_GOVERNANCE'));
    assert.ok(catalog.invariants.some(i => i.includes('AUTHENTICATED_FEEDBACK_IDEMPOTENCY')));
    assert.ok(catalog.invariants.some(i => i.includes('REVISION_PINNED_AUDITS')));
    assert.ok(catalog.invariants.some(i => i.includes('DETERMINISTIC_SCORING_ENGINE')));
    assert.ok(catalog.invariants.some(i => i.includes('HONEST_EFFECTIVENESS_ATTRIBUTION')));
    assert.ok(catalog.invariants.some(i => i.includes('AUDITOR_ZERO_MUTATION_GUARD')));
    assert.ok(catalog.invariants.some(i => i.includes('CORRECTIVE_ACTION_VERIFICATION')));
});

test('AC-02: Database Schema & Migration V271_1', () => {
    assert.ok(fs.existsSync(MIGRATION_PATH), 'V271_1 migration must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_knowledge_article_feedback'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_knowledge_quality_audits'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_knowledge_quality_findings'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_knowledge_review_schedules'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_knowledge_content_gaps'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_knowledge_corrective_actions'));
    assert.ok(sql.includes('feedback_id VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('audit_id VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('finding_id VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('schedule_id VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('gap_id VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('action_id VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('grouping_key VARCHAR(128) NOT NULL UNIQUE'));
    assert.ok(sql.includes('idx_skaf_user_article'));
});

test('AC-03: Quality Entity Models & Database Constraints', () => {
    assert.ok(fs.existsSync(FEEDBACK_ENTITY_PATH), 'Feedback entity must exist');
    assert.ok(fs.existsSync(AUDIT_ENTITY_PATH), 'Audit entity must exist');
    assert.ok(fs.existsSync(FINDING_ENTITY_PATH), 'Finding entity must exist');
    assert.ok(fs.existsSync(REVIEW_ENTITY_PATH), 'Review schedule entity must exist');
    assert.ok(fs.existsSync(GAP_ENTITY_PATH), 'Content gap entity must exist');
    assert.ok(fs.existsSync(ACTION_ENTITY_PATH), 'Corrective action entity must exist');

    const feedbackCode = fs.readFileSync(FEEDBACK_ENTITY_PATH, 'utf8');
    assert.ok(feedbackCode.includes('support_knowledge_article_feedback'));
    assert.ok(feedbackCode.includes('feedbackId'));
    assert.ok(feedbackCode.includes('isHelpful'));
    assert.ok(feedbackCode.includes('reviewStatus'));

    const auditCode = fs.readFileSync(AUDIT_ENTITY_PATH, 'utf8');
    assert.ok(auditCode.includes('support_knowledge_quality_audits'));
    assert.ok(auditCode.includes('checklistJson'));
    assert.ok(auditCode.includes('auditStatus'));
    assert.ok(auditCode.includes('totalScore'));

    const findingCode = fs.readFileSync(FINDING_ENTITY_PATH, 'utf8');
    assert.ok(findingCode.includes('support_knowledge_quality_findings'));
    assert.ok(findingCode.includes('findingCategory'));
    assert.ok(findingCode.includes('severity'));

    const reviewCode = fs.readFileSync(REVIEW_ENTITY_PATH, 'utf8');
    assert.ok(reviewCode.includes('support_knowledge_review_schedules'));
    assert.ok(reviewCode.includes('nextReviewDueAt'));
    assert.ok(reviewCode.includes('reviewIntervalDays'));

    const gapCode = fs.readFileSync(GAP_ENTITY_PATH, 'utf8');
    assert.ok(gapCode.includes('support_knowledge_content_gaps'));
    assert.ok(gapCode.includes('groupingKey'));
    assert.ok(gapCode.includes('occurrenceCount'));

    const actionCode = fs.readFileSync(ACTION_ENTITY_PATH, 'utf8');
    assert.ok(actionCode.includes('support_knowledge_corrective_actions'));
    assert.ok(actionCode.includes('verifiedBy'));
    assert.ok(actionCode.includes('verifiedAt'));
});

test('AC-04: Quality JPA Repositories', () => {
    assert.ok(fs.existsSync(FEEDBACK_REPO_PATH));
    assert.ok(fs.existsSync(AUDIT_REPO_PATH));
    assert.ok(fs.existsSync(FINDING_REPO_PATH));
    assert.ok(fs.existsSync(REVIEW_REPO_PATH));
    assert.ok(fs.existsSync(GAP_REPO_PATH));
    assert.ok(fs.existsSync(ACTION_REPO_PATH));

    const fbRepo = fs.readFileSync(FEEDBACK_REPO_PATH, 'utf8');
    assert.ok(fbRepo.includes('findByArticleIdAndUserId'));
    assert.ok(fbRepo.includes('countByArticleIdAndIsHelpful'));

    const gapRepo = fs.readFileSync(GAP_REPO_PATH, 'utf8');
    assert.ok(gapRepo.includes('findByGroupingKey'));

    const revRepo = fs.readFileSync(REVIEW_REPO_PATH, 'utf8');
    assert.ok(revRepo.includes('findByArticleId'));
    assert.ok(revRepo.includes('countOverdueReviews'));
});

test('AC-05: DTOs & Validation Annotations', () => {
    const files = fs.readdirSync(DTO_DIR);
    assert.ok(files.includes('SubmitArticleFeedbackRequest.java'));
    assert.ok(files.includes('ArticleFeedbackDto.java'));
    assert.ok(files.includes('ArticleFeedbackSummaryDto.java'));
    assert.ok(files.includes('CreateQualityAuditRequest.java'));
    assert.ok(files.includes('QualityAuditDto.java'));
    assert.ok(files.includes('CreateQualityFindingRequest.java'));
    assert.ok(files.includes('QualityFindingDto.java'));
    assert.ok(files.includes('QualityScoreDto.java'));
    assert.ok(files.includes('ContentGapDto.java'));
    assert.ok(files.includes('CorrectiveActionDto.java'));
    assert.ok(files.includes('KnowledgeQualityDashboardDto.java'));
    assert.ok(files.includes('ContentEffectivenessAnalyticsDto.java'));

    const submitReq = fs.readFileSync(path.join(DTO_DIR, 'SubmitArticleFeedbackRequest.java'), 'utf8');
    assert.ok(submitReq.includes('@NotNull'));
    assert.ok(submitReq.includes('helpful'));
});

test('AC-06: Security Evaluator & Role Governance', () => {
    assert.ok(fs.existsSync(SEC_EVALUATOR_PATH));
    const sec = fs.readFileSync(SEC_EVALUATOR_PATH, 'utf8');
    assert.ok(sec.includes('canViewKnowledgeQuality()'));
    assert.ok(sec.includes('canManageKnowledgeQualityAudits()'));
    assert.ok(sec.includes('canModerateFeedback()'));
    assert.ok(sec.includes('canManageContentGapsAndActions()'));
    assert.ok(sec.includes('SUPPORT_QUALITY_AUDITOR'));
});

test('AC-07: Article Feedback Submission & Authenticated Idempotency', () => {
    assert.ok(fs.existsSync(SERVICE_IMPL_PATH));
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('submitFeedback'));
    assert.ok(impl.includes('findByArticleIdAndUserId'));
    assert.ok(impl.includes('existingOpt.isPresent()'));
});

test('AC-08: Feedback Category Validation & Status Defaults', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('OUTDATED_INFORMATION'));
    assert.ok(impl.includes('UNCLEAR_INSTRUCTIONS'));
    assert.ok(impl.includes('MISSING_INFORMATION'));
    assert.ok(impl.includes('INCORRECT_INFORMATION'));
    assert.ok(impl.includes('BROKEN_INSTRUCTIONS_OR_LINKS'));
    assert.ok(impl.includes('"NEW"'));
});

test('AC-09: Feedback Moderation & Finding Generation', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('moderateFeedback'));
    assert.ok(impl.includes('Boolean.TRUE.equals(request.getCreateFinding())'));
    assert.ok(impl.includes('request.getFindingSeverity()'));
    assert.ok(impl.includes('reviewStatus'));
});

test('AC-10: Quality Audit Creation & Checklist Verification', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('createAudit'));
    assert.ok(impl.includes('request.getChecklist()'));
    assert.ok(impl.includes('calculateChecklistScore'));
    assert.ok(impl.includes('submitAudit'));
});

test('AC-11: Revision-Pinned Audit Immutability Invariant', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('revisionNumber'));
    assert.ok(impl.includes('Completed audits cannot be modified directly'));
});

test('AC-12: Quality Finding Creation & Severity Controls', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('createFinding'));
    assert.ok(impl.includes('updateFindingStatus'));
    assert.ok(impl.includes('CRITICAL'));
    assert.ok(impl.includes('HIGH'));
    assert.ok(impl.includes('MEDIUM'));
    assert.ok(impl.includes('LOW'));
});

test('AC-13: Review Schedule Tracking & Overdue Freshness Detection', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('evaluateReviewFreshness'));
    assert.ok(impl.includes('s.getNextReviewDueAt().isBefore(now)'));
    assert.ok(impl.includes('OVERDUE'));
    assert.ok(impl.includes('CURRENT'));
});

test('AC-14: Deterministic Quality Scoring Engine & Breakdown', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('calculateQualityScore'));
    assert.ok(impl.includes('v1.0'));
    assert.ok(impl.includes('checklistScore'));
    assert.ok(impl.includes('helpfulnessScore'));
    assert.ok(impl.includes('freshnessScore'));
    assert.ok(impl.includes('findingPenalty'));
    assert.ok(impl.includes('INSUFFICIENT_EVIDENCE'));
    assert.ok(impl.includes('limitationsDisclaimer'));
});

test('AC-15: Content Gap Grouping & Deduplication', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('createOrIncrementContentGap'));
    assert.ok(impl.includes('findByGroupingKey'));
    assert.ok(impl.includes('gap.getOccurrenceCount() + 1'));
    assert.ok(impl.includes('NEGATIVE_FEEDBACK_CLUSTER'));
});

test('AC-16: Corrective Action Governance & Verification Invariant', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('createCorrectiveAction'));
    assert.ok(impl.includes('updateCorrectiveAction'));
    assert.ok(impl.includes('verifiedBy'));
    assert.ok(impl.includes('verifiedAt'));
});

test('AC-17: Effectiveness Analytics & Troubleshooting Correlation', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('getEffectivenessAnalytics'));
    assert.ok(impl.includes('tsDeflection'));
    assert.ok(impl.includes('troubleshootingSessionRepository'));
});

test('AC-18: REST Controllers & Endpoint Protection', () => {
    assert.ok(fs.existsSync(PUBLIC_CONTROLLER_PATH));
    assert.ok(fs.existsSync(ADMIN_CONTROLLER_PATH));

    const pubCode = fs.readFileSync(PUBLIC_CONTROLLER_PATH, 'utf8');
    assert.ok(pubCode.includes('@RequestMapping("/api/v1/support/knowledge/articles/{articleId}/feedback")'));
    assert.ok(pubCode.includes('@PostMapping'));

    const adminCode = fs.readFileSync(ADMIN_CONTROLLER_PATH, 'utf8');
    assert.ok(adminCode.includes('@RequestMapping("/api/v1/support/admin/knowledge/quality")'));
    assert.ok(adminCode.includes('@PreAuthorize("@supportSecurity.canViewKnowledgeQuality()")'));
    assert.ok(adminCode.includes('@PreAuthorize("@supportSecurity.canModerateFeedback()")'));
    assert.ok(adminCode.includes('@PreAuthorize("@supportSecurity.canManageKnowledgeQualityAudits()")'));
    assert.ok(adminCode.includes('@PreAuthorize("@supportSecurity.canManageContentGapsAndActions()")'));
});

test('AC-19: Frontend UI Controls & Modals Integration', () => {
    assert.ok(fs.existsSync(HTML_PATH));
    const html = fs.readFileSync(HTML_PATH, 'utf8');
    assert.ok(html.includes('id="kb-subtab-quality"'));
    assert.ok(html.includes('id="kb-reader-feedback-widget"'));
    assert.ok(html.includes('id="btn-feedback-yes"'));
    assert.ok(html.includes('id="btn-feedback-no"'));
    assert.ok(html.includes('id="btn-submit-feedback"'));
    assert.ok(html.includes('id="kb-view-quality"'));
    assert.ok(html.includes('id="kq-pill-articles"'));
    assert.ok(html.includes('id="kq-pill-feedback"'));
    assert.ok(html.includes('id="kq-pill-audits"'));
    assert.ok(html.includes('id="kq-pill-gaps"'));
    assert.ok(html.includes('id="kq-pill-analytics"'));
    assert.ok(html.includes('id="modal-inspect-quality-score"'));
    assert.ok(html.includes('id="modal-create-quality-audit"'));
    assert.ok(html.includes('id="modal-moderate-feedback"'));
    assert.ok(html.includes('id="modal-create-content-gap"'));
    assert.ok(html.includes('id="modal-create-corrective-action"'));
});

test('AC-20: Frontend API Client Layer & Auditor Zero-Mutation Guard', () => {
    assert.ok(fs.existsSync(API_JS_PATH));
    assert.ok(fs.existsSync(DASHBOARD_JS_PATH));

    const apiCode = fs.readFileSync(API_JS_PATH, 'utf8');
    assert.ok(apiCode.includes('submitArticleFeedback'));
    assert.ok(apiCode.includes('getArticleFeedbackSummary'));
    assert.ok(apiCode.includes('getQualityDashboardOverview'));
    assert.ok(apiCode.includes('getFeedbackQueue'));
    assert.ok(apiCode.includes('moderateFeedback'));
    assert.ok(apiCode.includes('getQualityAudits'));
    assert.ok(apiCode.includes('createQualityAudit'));
    assert.ok(apiCode.includes('submitQualityAudit'));
    assert.ok(apiCode.includes('getQualityFindings'));
    assert.ok(apiCode.includes('getReviewSchedules'));
    assert.ok(apiCode.includes('getArticleQualityScore'));
    assert.ok(apiCode.includes('getContentGaps'));
    assert.ok(apiCode.includes('createContentGap'));
    assert.ok(apiCode.includes('getKnowledgeCorrectiveActions'));
    assert.ok(apiCode.includes('getEffectivenessAnalytics'));

    const jsCode = fs.readFileSync(DASHBOARD_JS_PATH, 'utf8');
    assert.ok(jsCode.includes('setupKnowledgeQualityControls'));
    assert.ok(jsCode.includes('loadQualityDashboardOverview'));
    assert.ok(jsCode.includes('loadArticleFeedbackSummary'));
    assert.ok(jsCode.includes('isQualityAuditor'));
    assert.ok(jsCode.includes('Auditor Zero-Mutation Guard'));
});
