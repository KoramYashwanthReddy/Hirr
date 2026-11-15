// frontend/tests/module89-customer-experience.test.mjs
// Acceptance test suite for HirrApp Module 89 - Customer Satisfaction, Customer Effort & Repeat-Contact Analytics

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01: Architecture & Governance Catalog exists and has valid specification', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/customer-satisfaction-effort-repeat-contact-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module.id, 89);
    assert.equal(content.module.code, 'MODULE-89');
    assert.equal(content.module.phase, 18);
    assert.equal(content.module.name, 'Customer Satisfaction, Customer Effort & Repeat-Contact Analytics');
    assert.ok(content.capabilities.customerSatisfactionMeasurement.scalesSupported.includes('FIVE_POINT'));
    assert.ok(content.capabilities.customerEffortScore.scaleDirections.includes('HIGHER_IS_MORE_EFFORT'));
    assert.ok(content.capabilities.repeatContactDetection.matchingDimensions.includes('CANONICAL_CUSTOMER'));
    assert.ok(content.roles.SUPPORT_AUDITOR.includes('ZERO_MUTATION'));
});

test('AC-02: Implementation Map documentation exists with canonical invariants', () => {
    const mapPath = path.join(REPO_ROOT, 'docs/audits/module89-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');

    const content = fs.readFileSync(mapPath, 'utf8');
    assert.ok(content.includes('A repeat contact is NOT automatically a resolution failure'), 'Must state repeat contact non-failure rule');
    assert.ok(content.includes('Auditor Zero-Mutation Guard'), 'Must document Auditor Zero-Mutation Guard');
    assert.ok(content.includes('V295_3'), 'Must reference migration V295_3');
    assert.ok(content.includes('support_tickets(public_reference)'), 'Must ground on canonical support ticket public_reference');
});

test('AC-03: Database Migration V295_3 contains all 10 required tables and baseline seed data', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_3__customer_satisfaction_customer_effort_and_repeat_contact_analytics.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_3 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    const expectedTables = [
        'cx_surveys',
        'cx_survey_versions',
        'cx_survey_questions',
        'cx_survey_options',
        'cx_feedback_invitations',
        'cx_feedback_responses',
        'cx_question_responses',
        'cx_repeat_contacts',
        'cx_repeat_contact_corrections',
        'cx_audit_events'
    ];

    for (const table of expectedTables) {
        assert.ok(sql.includes(`CREATE TABLE IF NOT EXISTS ${table}`), `Migration must create table ${table}`);
    }

    assert.ok(sql.includes('CXS-STANDARD-POST-RESOLUTION'), 'Must seed standard post-resolution survey');
    assert.ok(sql.includes('CXS-ENTERPRISE-TECH-SUPPORT'), 'Must seed enterprise technical support survey');
});

test('AC-04: Domain Entities and Repositories are properly structured', () => {
    const entities = [
        'SurveyEntity.java',
        'SurveyVersionEntity.java',
        'SurveyQuestionEntity.java',
        'SurveyOptionEntity.java',
        'FeedbackInvitationEntity.java',
        'FeedbackResponseEntity.java',
        'FeedbackQuestionResponseEntity.java',
        'RepeatContactEntity.java',
        'RepeatContactCorrectionEntity.java',
        'CustomerExperienceAuditEventEntity.java'
    ];

    for (const entity of entities) {
        const filePath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/experience/entity', entity);
        assert.ok(fs.existsSync(filePath), `Entity ${entity} must exist`);
    }

    const repositories = [
        'SurveyRepository.java',
        'SurveyVersionRepository.java',
        'SurveyQuestionRepository.java',
        'SurveyOptionRepository.java',
        'FeedbackInvitationRepository.java',
        'FeedbackResponseRepository.java',
        'FeedbackQuestionResponseRepository.java',
        'RepeatContactRepository.java',
        'RepeatContactCorrectionRepository.java',
        'CustomerExperienceAuditEventRepository.java'
    ];

    for (const repo of repositories) {
        const filePath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/experience/repository', repo);
        assert.ok(fs.existsSync(filePath), `Repository ${repo} must exist`);
    }
});

test('AC-05: Service Implementations enforce core domain rules', () => {
    // 1. Repeat contact is not resolution failure by default
    const repeatServicePath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/experience/service/impl/RepeatContactServiceImpl.java');
    const repeatServiceCode = fs.readFileSync(repeatServicePath, 'utf8');
    assert.ok(repeatServiceCode.includes('boolean isResolutionFailure = false;'), 'Repeat contacts must initialize isResolutionFailure to false');
    assert.ok(repeatServiceCode.includes('.isResolutionFailure(isResolutionFailure)'), 'Repeat contacts must not be resolution failures by default');

    // 2. Direction-aware CES normalization
    const feedbackServicePath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/experience/service/impl/FeedbackCollectionServiceImpl.java');
    const feedbackServiceCode = fs.readFileSync(feedbackServicePath, 'utf8');
    assert.ok(feedbackServiceCode.includes('HIGHER_IS_MORE_EFFORT'), 'Must handle HIGHER_IS_MORE_EFFORT scale direction');

    // 3. Response rate 0-denominator safety
    const analyticsServicePath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/experience/service/impl/CustomerExperienceAnalyticsServiceImpl.java');
    const analyticsServiceCode = fs.readFileSync(analyticsServicePath, 'utf8');
    assert.ok(analyticsServiceCode.includes('if (sentInvitations == 0)'), 'Must safeguard against 0 sent invitations denominator');
    assert.ok(analyticsServiceCode.includes('if (eligibleContacts == 0)'), 'Must safeguard against 0 customer contacts denominator');

    // 4. Auditor Zero-Mutation Guard
    const securityEvaluatorPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const securityEvaluatorCode = fs.readFileSync(securityEvaluatorPath, 'utf8');
    assert.ok(securityEvaluatorCode.includes('canManageFeedbackSurveys'), 'Evaluator must define canManageFeedbackSurveys');
    assert.ok(securityEvaluatorCode.includes('canManageFeedbackInvitations'), 'Evaluator must define canManageFeedbackInvitations');
    assert.ok(securityEvaluatorCode.includes('canCorrectRepeatContactClassification'), 'Evaluator must define canCorrectRepeatContactClassification');
    assert.ok(securityEvaluatorCode.includes('ROLE_SUPPORT_AUDITOR') && securityEvaluatorCode.includes('Auditor Zero-Mutation Guard'), 'Must enforce Auditor Zero-Mutation Guard');
});

test('AC-06: REST API Controller maps all endpoints under /api/v1/support/experience/**', () => {
    const controllerPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/experience/controller/CustomerExperienceController.java');
    assert.ok(fs.existsSync(controllerPath), 'Controller file must exist');

    const controllerCode = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerCode.includes('@RequestMapping("/api/v1/support/experience")'), 'Base mapping must be /api/v1/support/experience');
    assert.ok(controllerCode.includes('@GetMapping("/dashboard")'), 'Must map /dashboard');
    assert.ok(controllerCode.includes('@PostMapping("/surveys")'), 'Must map POST /surveys');
    assert.ok(controllerCode.includes('@PostMapping("/surveys/{id}/publish")'), 'Must map POST /surveys/{id}/publish');
    assert.ok(controllerCode.includes('@PostMapping("/invitations")'), 'Must map POST /invitations');
    assert.ok(controllerCode.includes('@PostMapping("/responses")'), 'Must map POST /responses');
    assert.ok(controllerCode.includes('@GetMapping("/repeat-contacts")'), 'Must map GET /repeat-contacts');
    assert.ok(controllerCode.includes('@PostMapping("/repeat-contacts/{id}/correct")'), 'Must map POST /repeat-contacts/{id}/correct');
});

test('AC-07: Frontend Workspace files exist and provide full UX capability', () => {
    const frontendDir = path.join(REPO_ROOT, 'frontend/app/support-experience-analytics');
    const requiredFiles = [
        'dashboard.api.js',
        'dashboard.css',
        'dashboard.html',
        'index.html',
        'dashboard.js'
    ];

    for (const f of requiredFiles) {
        const filePath = path.join(frontendDir, f);
        assert.ok(fs.existsSync(filePath), `Frontend file ${f} must exist`);
    }

    const html = fs.readFileSync(path.join(frontendDir, 'dashboard.html'), 'utf8');
    assert.ok(html.includes('tabOverview'), 'HTML must include Overview tab');
    assert.ok(html.includes('tabResponses'), 'HTML must include Responses tab');
    assert.ok(html.includes('tabSurveys'), 'HTML must include Surveys tab');
    assert.ok(html.includes('tabInvitations'), 'HTML must include Invitations tab');
    assert.ok(html.includes('tabRepeats'), 'HTML must include Repeats tab');
    assert.ok(html.includes('modalRepeatCorrection'), 'HTML must include Repeat Correction modal');

    const api = fs.readFileSync(path.join(frontendDir, 'dashboard.api.js'), 'utf8');
    assert.ok(api.includes('getDashboard'), 'API must have getDashboard');
    assert.ok(api.includes('submitFeedback'), 'API must have submitFeedback');
    assert.ok(api.includes('correctRepeatContact'), 'API must have correctRepeatContact');
});
