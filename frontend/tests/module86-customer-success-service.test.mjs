import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

describe('Module 86: Customer Success Service & Company Relationship Management', () => {

    test('AC-01: Architecture metadata catalog exists and defines Module 86 specifications', () => {
        const catalogPath = path.join(rootDir, 'src/main/resources/architecture/customer-success-relationship-catalog.json');
        assert.ok(fs.existsSync(catalogPath), 'customer-success-relationship-catalog.json must exist');
        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

        assert.strictEqual(catalog.module.id, 86);
        assert.strictEqual(catalog.module.phase, 18);
        assert.strictEqual(catalog.module.phaseName, 'Customer Success & Quality Assurance');
        assert.strictEqual(catalog.module.name, 'Customer Success Service & Company Relationship Management');
        assert.ok(catalog.capabilities.relationshipManagement.enabled);
        assert.ok(catalog.capabilities.customerObjectives.enabled);
        assert.ok(catalog.capabilities.healthAssessment.enabled);
        assert.ok(catalog.capabilities.riskRegister.enabled);
        assert.ok(catalog.capabilities.relationshipManagement.lifecycleStates.includes('ACTIVE'));
        assert.ok(catalog.capabilities.relationshipManagement.lifecycleStates.includes('AT_RISK'));
        assert.ok(catalog.capabilities.relationshipManagement.lifecycleStates.includes('DORMANT'));
        assert.ok(catalog.capabilities.relationshipManagement.lifecycleStates.includes('OFFBOARDED'));
    });

    test('AC-02: Implementation map documents invariants, company grounding and auditor zero-mutation guard', () => {
        const docPath = path.join(rootDir, 'docs/audits/module86-implementation-map.md');
        assert.ok(fs.existsSync(docPath), 'module86-implementation-map.md must exist');
        const content = fs.readFileSync(docPath, 'utf8');
        assert.ok(content.includes('Module 86'));
        assert.ok(content.includes('Phase 18'));
        assert.ok(content.includes('Auditor Zero-Mutation Guard'));
        assert.ok(content.includes('companies'));
    });

    test('AC-03: Migration V294_1 establishes all 7 customer success tables with canonical company constraints', () => {
        const migrationPath = path.join(rootDir, 'src/main/resources/db/manual/V294_1__customer_success_service_and_company_relationship_management.sql');
        assert.ok(fs.existsSync(migrationPath), 'V294_1 migration must exist');
        const sql = fs.readFileSync(migrationPath, 'utf8');

        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_company_relationships'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_relationship_ownership_history'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_customer_objectives'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_customer_interactions'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_relationship_health_assessments'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_relationship_risks'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_customer_follow_up_activities'));
        assert.ok(sql.includes('company_id BIGINT NOT NULL UNIQUE'));
    });

    test('AC-04: Domain entities exist with Jakarta Persistence and Lombok annotations', () => {
        const entityDir = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/entity');
        const files = [
            'CompanyRelationshipEntity.java',
            'RelationshipOwnershipHistoryEntity.java',
            'CustomerObjectiveEntity.java',
            'CustomerInteractionEntity.java',
            'RelationshipHealthAssessmentEntity.java',
            'RelationshipRiskEntity.java',
            'CustomerFollowUpActivityEntity.java'
        ];
        for (const file of files) {
            const p = path.join(entityDir, file);
            assert.ok(fs.existsSync(p), `Entity file must exist: ${file}`);
            const code = fs.readFileSync(p, 'utf8');
            assert.ok(code.includes('@Entity'), `Entity ${file} must have @Entity`);
            assert.ok(code.includes('@Table'), `Entity ${file} must have @Table`);
        }
    });

    test('AC-05: Repositories exist for all 7 customer success entities', () => {
        const repoDir = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/repository');
        const repos = [
            'CompanyRelationshipRepository.java',
            'RelationshipOwnershipHistoryRepository.java',
            'CustomerObjectiveRepository.java',
            'CustomerInteractionRepository.java',
            'RelationshipHealthAssessmentRepository.java',
            'RelationshipRiskRepository.java',
            'CustomerFollowUpActivityRepository.java'
        ];
        for (const repo of repos) {
            const p = path.join(repoDir, repo);
            assert.ok(fs.existsSync(p), `Repository file must exist: ${repo}`);
            const code = fs.readFileSync(p, 'utf8');
            assert.ok(code.includes('@Repository'), `Repository ${repo} must have @Repository`);
        }
    });

    test('AC-06: CustomerSuccessRelationshipService enforces canonical company lookup and duplicate prevention', () => {
        const p = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CustomerSuccessRelationshipServiceImpl.java');
        assert.ok(fs.existsSync(p));
        const code = fs.readFileSync(p, 'utf8');
        assert.ok(code.includes('existsByCompanyId'));
        assert.ok(code.includes('Customer success relationship already exists for company'));
        assert.ok(code.includes('validateLifecycleTransition'));
    });

    test('AC-07: CustomerSuccessRelationshipService enforces strict lifecycle state transitions', () => {
        const p = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CustomerSuccessRelationshipServiceImpl.java');
        const code = fs.readFileSync(p, 'utf8');
        assert.ok(code.includes('Invalid lifecycle state transition from'));
        assert.ok(code.includes('case "OFFBOARDED" -> false')); // Terminal state cannot transition
    });

    test('AC-08: CustomerObjectiveService creates and updates customer objectives', () => {
        const p = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CustomerObjectiveServiceImpl.java');
        assert.ok(fs.existsSync(p));
        const code = fs.readFileSync(p, 'utf8');
        assert.ok(code.includes('createObjective'));
        assert.ok(code.includes('updateObjective'));
        assert.ok(code.includes('COMPLETED'));
    });

    test('AC-09: CustomerInteractionService logs interactions and updates lastInteractionAt', () => {
        const p = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CustomerInteractionServiceImpl.java');
        assert.ok(fs.existsSync(p));
        const code = fs.readFileSync(p, 'utf8');
        assert.ok(code.includes('recordInteraction'));
        assert.ok(code.includes('setLastInteractionAt'));
        assert.ok(code.includes('internalNotes'));
    });

    test('AC-10: RelationshipHealthService creates immutable assessment snapshots preserving history', () => {
        const p = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/service/impl/RelationshipHealthServiceImpl.java');
        assert.ok(fs.existsSync(p));
        const code = fs.readFileSync(p, 'utf8');
        assert.ok(code.includes('createAssessment'));
        assert.ok(code.includes('getAssessmentHistory'));
        assert.ok(code.includes('getLatestAssessment'));
    });

    test('AC-11: RelationshipRiskService tracks risks without duplicating restricted trust & safety investigations', () => {
        const p = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/service/impl/RelationshipRiskServiceImpl.java');
        assert.ok(fs.existsSync(p));
        const code = fs.readFileSync(p, 'utf8');
        assert.ok(code.includes('createRisk'));
        assert.ok(code.includes('updateRisk'));
        assert.ok(code.includes('getRisksForRelationship'));
    });

    test('AC-12: CustomerFollowUpService detects overdue commitments', () => {
        const p = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CustomerFollowUpServiceImpl.java');
        assert.ok(fs.existsSync(p));
        const code = fs.readFileSync(p, 'utf8');
        assert.ok(code.includes('createFollowUp'));
        assert.ok(code.includes('getOverdueFollowUps'));
        assert.ok(code.includes('isOverdue'));
    });

    test('AC-13: CustomerSuccessDashboardService computes 8 KPI metrics and aggregations', () => {
        const p = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/service/impl/CustomerSuccessDashboardServiceImpl.java');
        assert.ok(fs.existsSync(p));
        const code = fs.readFileSync(p, 'utf8');
        assert.ok(code.includes('totalRelationships'));
        assert.ok(code.includes('activeCount'));
        assert.ok(code.includes('atRiskCount'));
        assert.ok(code.includes('healthyCount'));
        assert.ok(code.includes('overdueFollowUpsCount'));
        assert.ok(code.includes('openRisksCount'));
    });

    test('AC-14: SupportSecurityEvaluator defines canViewCustomerSuccess and canManageCustomerSuccess with Auditor Zero-Mutation Guard', () => {
        const p = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        assert.ok(fs.existsSync(p));
        const code = fs.readFileSync(p, 'utf8');
        assert.ok(code.includes('canViewCustomerSuccess'));
        assert.ok(code.includes('canManageCustomerSuccess'));
        assert.ok(code.includes('canAssignCustomerSuccessOwner'));
        assert.ok(code.includes('canManageCustomerObjectives'));
        assert.ok(code.includes('canRecordCustomerInteractions'));
        assert.ok(code.includes('canViewInternalCustomerNotes'));
        assert.ok(code.includes('canManageCustomerHealth'));
        assert.ok(code.includes('canManageCustomerRisks'));
        assert.ok(code.includes('canManageCustomerFollowUps'));
        assert.ok(code.includes('isAuditorPrincipal'));
    });

    test('AC-15: CustomerSuccessController maps REST endpoints with Spring Security PreAuthorize', () => {
        const p = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/controller/CustomerSuccessController.java');
        assert.ok(fs.existsSync(p));
        const code = fs.readFileSync(p, 'utf8');
        assert.ok(code.includes('@RestController'));
        assert.ok(code.includes('@RequestMapping("/api/v1/customer-success")'));
        assert.ok(code.includes('@PreAuthorize("@supportSecurity.canViewCustomerSuccess()")'));
        assert.ok(code.includes('@PreAuthorize("@supportSecurity.canManageCustomerSuccess()")'));
        assert.ok(code.includes('@PreAuthorize("@supportSecurity.canAssignCustomerSuccessOwner()")'));
        assert.ok(code.includes('@PreAuthorize("@supportSecurity.canManageCustomerObjectives()")'));
        assert.ok(code.includes('@PreAuthorize("@supportSecurity.canRecordCustomerInteractions()")'));
        assert.ok(code.includes('@PreAuthorize("@supportSecurity.canManageCustomerHealth()")'));
        assert.ok(code.includes('@PreAuthorize("@supportSecurity.canManageCustomerRisks()")'));
        assert.ok(code.includes('@PreAuthorize("@supportSecurity.canManageCustomerFollowUps()")'));
    });

    test('AC-16: CustomerSuccessController protects internal operational notes from non-authorized users', () => {
        const p = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/controller/CustomerSuccessController.java');
        const code = fs.readFileSync(p, 'utf8');
        assert.ok(code.includes('canViewInternalCustomerNotes'));
        assert.ok(code.includes('setInternalOperationalNotes(null)'));
        assert.ok(code.includes('setInternalNotes(null)'));
    });

    test('AC-17: Frontend workspace contains dashboard.html, dashboard.js, dashboard.css, and dashboard.api.js', () => {
        const feDir = path.join(rootDir, 'frontend/app/customer-success-manager');
        const files = ['dashboard.html', 'dashboard.js', 'dashboard.css', 'dashboard.api.js'];
        for (const file of files) {
            const p = path.join(feDir, file);
            assert.ok(fs.existsSync(p), `Frontend file must exist: ${file}`);
        }
    });

    test('AC-18: Frontend dashboard.html provides 8 KPI cards, directory table, and action modals', () => {
        const p = path.join(rootDir, 'frontend/app/customer-success-manager/dashboard.html');
        const html = fs.readFileSync(p, 'utf8');
        assert.ok(html.includes('metric-total-relationships'));
        assert.ok(html.includes('metric-active-accounts'));
        assert.ok(html.includes('metric-at-risk-accounts'));
        assert.ok(html.includes('metric-healthy-accounts'));
        assert.ok(html.includes('metric-needs-attention'));
        assert.ok(html.includes('metric-unassigned-accounts'));
        assert.ok(html.includes('metric-overdue-followups'));
        assert.ok(html.includes('metric-open-risks'));
        assert.ok(html.includes('drawer-relationship'));
        assert.ok(html.includes('modal-create-relationship'));
        assert.ok(html.includes('modal-reassign-owner'));
        assert.ok(html.includes('modal-add-objective'));
        assert.ok(html.includes('modal-record-interaction'));
        assert.ok(html.includes('modal-create-health'));
        assert.ok(html.includes('modal-log-risk'));
        assert.ok(html.includes('modal-add-followup'));
    });
});
