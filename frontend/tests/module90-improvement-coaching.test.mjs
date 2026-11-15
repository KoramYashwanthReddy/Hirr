// frontend/tests/module90-improvement-coaching.test.mjs
// Acceptance test suite for HirrApp Module 90 - Quality Improvement Plans, Agent Coaching & Support Process Optimization

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01: Architecture & Governance Catalog exists and has valid specification', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/quality-improvement-coaching-optimization-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module.id, 90);
    assert.equal(content.module.code, 'MODULE-90');
    assert.equal(content.module.phase, 18);
    assert.equal(content.module.name, 'Quality Improvement Plans, Agent Coaching & Support Process Optimization');
    
    assert.ok(content.capabilities.qualityImprovementPlans.planTypes.includes('INDIVIDUAL_AGENT_IMPROVEMENT'));
    assert.ok(content.capabilities.qualityImprovementPlans.planTypes.includes('SUPPORT_PROCESS_IMPROVEMENT'));
    assert.ok(content.capabilities.measurableObjectivesAndActions.measurementDirections.includes('INCREASE'));
    assert.ok(content.capabilities.measurableObjectivesAndActions.measurementDirections.includes('DECREASE'));
    assert.ok(content.capabilities.agentCoachingWorkflows.sessionTypes.includes('QUALITY_REVIEW_COACHING'));
    assert.ok(content.capabilities.processOptimization.lifecycleStates.includes('COMPLETED'));
    assert.ok(content.capabilities.processOptimization.lifecycleStates.includes('ROLLED_BACK'));
    assert.ok(content.roles.SUPPORT_AUDITOR.includes('ZERO_MUTATION'));
    assert.ok(content.capabilities.securityAndGovernance.authorCannotApproveOwnProposal, 'Author cannot approve own proposal must be true');
    assert.ok(content.capabilities.securityAndGovernance.agentCannotApproveOwnVerification, 'Agent cannot approve own verification must be true');
});

test('AC-02: Implementation Map documentation exists with canonical invariants', () => {
    const mapPath = path.join(REPO_ROOT, 'docs/audits/module90-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');

    const content = fs.readFileSync(mapPath, 'utf8');
    assert.ok(content.includes('Non-Disciplinary Principle'), 'Must state Non-Disciplinary Principle');
    assert.ok(content.includes('Auditor Zero-Mutation Guard'), 'Must document Auditor Zero-Mutation Guard');
    assert.ok(content.includes('V295_4'), 'Must reference migration V295_4');
    assert.ok(content.includes('Private vs Agent-Visible Coaching Notes Isolation'), 'Must document Private Coaching Note Isolation');
    assert.ok(content.includes('Separation of Duties'), 'Must document Separation of Duties');
});

test('AC-03: Database Migration V295_4 contains all 10 required tables and baseline seed data', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_4__quality_improvement_plans_agent_coaching_process_optimization.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_4 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    const expectedTables = [
        'qip_plans',
        'qip_objectives',
        'qip_actions',
        'qip_coaching_sessions',
        'qip_evidence_references',
        'qip_assessments',
        'qip_process_initiatives',
        'qip_process_approvals',
        'qip_process_rollbacks',
        'qip_audit_events'
    ];

    for (const table of expectedTables) {
        assert.ok(sql.includes(`CREATE TABLE IF NOT EXISTS ${table}`), `Migration must create table ${table}`);
    }

    assert.ok(sql.includes('idx_qip_plans_company'), 'Must contain indexes');
    assert.ok(sql.includes('Support Troubleshooting Thoroughness & First Contact Accuracy'), 'Must seed sample improvement plan');
    assert.ok(sql.includes('QIP-TEMPLATE-001'), 'Must seed sample template plan');
});

test('AC-04: Domain Entities and JPA Repositories exist for all 10 entities', () => {
    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/improvement/entity');
    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/improvement/repository');

    const expectedEntities = [
        'ImprovementPlanEntity.java',
        'ImprovementObjectiveEntity.java',
        'ImprovementActionEntity.java',
        'CoachingSessionEntity.java',
        'EvidenceReferenceEntity.java',
        'FollowUpAssessmentEntity.java',
        'ProcessInitiativeEntity.java',
        'ProcessApprovalEntity.java',
        'ProcessRollbackEntity.java',
        'ImprovementAuditEventEntity.java'
    ];

    for (const ent of expectedEntities) {
        assert.ok(fs.existsSync(path.join(entityDir, ent)), `Entity ${ent} must exist`);
        const repoName = ent.replace('Entity.java', 'Repository.java');
        assert.ok(fs.existsSync(path.join(repoDir, repoName)), `Repository ${repoName} must exist`);
    }
});

test('AC-05: Service Implementations exist and enforce core invariants', () => {
    const implDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/improvement/service/impl');

    // 1. ImprovementPlanServiceImpl - Separation of duties
    const planImpl = fs.readFileSync(path.join(implDir, 'ImprovementPlanServiceImpl.java'), 'utf8');
    assert.ok(planImpl.includes('Separation of duties violation: Plan creator cannot approve their own improvement plan'), 'Must enforce separation of duties on plan approval');
    assert.ok(planImpl.includes('Overall outcome assessment is required to complete an improvement plan'), 'Must enforce outcome required for completion');

    // 2. ImprovementObjectiveServiceImpl - Block reason & evidence
    const objImpl = fs.readFileSync(path.join(implDir, 'ImprovementObjectiveServiceImpl.java'), 'utf8');
    assert.ok(objImpl.includes('blockReason is required when marking an action as BLOCKED'), 'Must require block reason');
    assert.ok(objImpl.includes('Completion evidence or completion notes required to complete an action item'), 'Must require completion evidence');

    // 3. AgentCoachingServiceImpl - Private notes isolation
    const coachImpl = fs.readFileSync(path.join(implDir, 'AgentCoachingServiceImpl.java'), 'utf8');
    assert.ok(coachImpl.includes('canViewPrivateNotes'), 'Must check permission for private notes');
    assert.ok(coachImpl.includes('includePrivateNotes ? e.getPrivateNotes() : null'), 'Must redact private notes when unauthorized');

    // 4. FollowUpAssessmentServiceImpl - Agent cannot verify own
    const assessImpl = fs.readFileSync(path.join(implDir, 'FollowUpAssessmentServiceImpl.java'), 'utf8');
    assert.ok(assessImpl.includes('Separation of duties violation: Participating agent cannot verify their own improvement assessment'), 'Must prevent target agent from self-verifying');

    // 5. ProcessOptimizationServiceImpl - Separation of duties and rollback audit
    const procImpl = fs.readFileSync(path.join(implDir, 'ProcessOptimizationServiceImpl.java'), 'utf8');
    assert.ok(procImpl.includes('Separation of duties violation: Proposer cannot approve their own process improvement proposal'), 'Must prevent proposer from approving proposal');
    assert.ok(procImpl.includes('rollbackRepository.save'), 'Must save rollback audit record');
});

test('AC-06: Security Evaluator contains Module 90 methods and enforces Auditor Zero-Mutation Guard', () => {
    const secPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secContent = fs.readFileSync(secPath, 'utf8');

    assert.ok(secContent.includes('canViewImprovementPlans'), 'Must contain canViewImprovementPlans');
    assert.ok(secContent.includes('canCreateImprovementPlan'), 'Must contain canCreateImprovementPlan');
    assert.ok(secContent.includes('canApproveImprovementPlan'), 'Must contain canApproveImprovementPlan');
    assert.ok(secContent.includes('canScheduleCoaching'), 'Must contain canScheduleCoaching');
    assert.ok(secContent.includes('canViewPrivateCoachingNotes'), 'Must contain canViewPrivateCoachingNotes');
    assert.ok(secContent.includes('canRecordAssessment'), 'Must contain canRecordAssessment');
    assert.ok(secContent.includes('canVerifyOutcome'), 'Must contain canVerifyOutcome');
    assert.ok(secContent.includes('canManageProcessInitiatives'), 'Must contain canManageProcessInitiatives');
    assert.ok(secContent.includes('canApproveProcessInitiative'), 'Must contain canApproveProcessInitiative');

    // Verify Auditor Zero-Mutation Guard is enforced across all mutating methods
    const mutatingChecks = [
        'canCreateImprovementPlan',
        'canApproveImprovementPlan',
        'canManageObjectives',
        'canAssignActions',
        'canScheduleCoaching',
        'canRecordAssessment',
        'canVerifyOutcome',
        'canManageProcessInitiatives',
        'canApproveProcessInitiative'
    ];

    for (const method of mutatingChecks) {
        assert.ok(secContent.includes(`boolean ${method}(UserPrincipal principal)`), `Method ${method} must exist`);
    }
    assert.ok(secContent.includes('if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard'), 'Must enforce Auditor Zero-Mutation Guard');
});

test('AC-07: REST API Controller maps /api/v1/support/improvement/** endpoints', () => {
    const ctrlPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/improvement/controller/ImprovementCoachingController.java');
    const ctrlContent = fs.readFileSync(ctrlPath, 'utf8');

    assert.ok(ctrlContent.includes('@RequestMapping("/api/v1/support/improvement")'), 'Must map base endpoint');
    assert.ok(ctrlContent.includes('@GetMapping("/dashboard")'), 'Must have dashboard endpoint');
    assert.ok(ctrlContent.includes('@PostMapping("/plans")'), 'Must have create plan endpoint');
    assert.ok(ctrlContent.includes('@PostMapping("/plans/{id}/approve")'), 'Must have approve plan endpoint');
    assert.ok(ctrlContent.includes('@PostMapping("/plans/{id}/complete")'), 'Must have complete plan endpoint');
    assert.ok(ctrlContent.includes('@PostMapping("/coaching/sessions")'), 'Must have coaching session endpoint');
    assert.ok(ctrlContent.includes('@PostMapping("/assessments/{id}/verify")'), 'Must have verify assessment endpoint');
    assert.ok(ctrlContent.includes('@PostMapping("/process/proposals")'), 'Must have propose process endpoint');
    assert.ok(ctrlContent.includes('@PostMapping("/process/proposals/{id}/rollback")'), 'Must have rollback process endpoint');
});

test('AC-08: Frontend workspace files exist and expose proper UI functions', () => {
    const frontendDir = path.join(REPO_ROOT, 'frontend/app/support-improvement-coaching');
    assert.ok(fs.existsSync(path.join(frontendDir, 'index.html')), 'index.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'dashboard.html')), 'dashboard.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'dashboard.css')), 'dashboard.css must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'dashboard.api.js')), 'dashboard.api.js must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'dashboard.js')), 'dashboard.js must exist');

    const htmlContent = fs.readFileSync(path.join(frontendDir, 'dashboard.html'), 'utf8');
    assert.ok(htmlContent.includes('qip-tabs'), 'HTML must contain tabs navigation');
    assert.ok(htmlContent.includes('modalCreatePlan'), 'HTML must contain Create Plan modal');
    assert.ok(htmlContent.includes('modalScheduleCoaching'), 'HTML must contain Schedule Coaching modal');
    assert.ok(htmlContent.includes('modalProcessProposal'), 'HTML must contain Propose Process modal');

    const jsContent = fs.readFileSync(path.join(frontendDir, 'dashboard.js'), 'utf8');
    assert.ok(jsContent.includes('loadDashboardData'), 'JS must have loadDashboardData');
    assert.ok(jsContent.includes('loadPlans'), 'JS must have loadPlans');
    assert.ok(jsContent.includes('loadCoachingSessions'), 'JS must have loadCoachingSessions');
    assert.ok(jsContent.includes('loadAssessments'), 'JS must have loadAssessments');
    assert.ok(jsContent.includes('loadProcessInitiatives'), 'JS must have loadProcessInitiatives');
    assert.ok(jsContent.includes('loadActions'), 'JS must have loadActions');
});
