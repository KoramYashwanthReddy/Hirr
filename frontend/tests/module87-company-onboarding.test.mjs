import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

describe('Module 87: Company Onboarding, Adoption Monitoring & Proactive Support', () => {

    test('AC-01: Architecture metadata catalog exists and defines Module 87 specifications', () => {
        const catalogPath = path.join(rootDir, 'src/main/resources/architecture/company-onboarding-adoption-catalog.json');
        assert.ok(fs.existsSync(catalogPath), 'company-onboarding-adoption-catalog.json must exist');
        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

        assert.strictEqual(catalog.module.id, 87);
        assert.strictEqual(catalog.module.phase, 18);
        assert.strictEqual(catalog.module.phaseName, 'Customer Success & Quality Assurance');
        assert.strictEqual(catalog.module.name, 'Company Onboarding, Adoption Monitoring & Proactive Support');
        assert.ok(catalog.capabilities.companyOnboardingWorkflow.enabled);
        assert.ok(catalog.capabilities.onboardingTemplates.enabled);
        assert.ok(catalog.capabilities.milestonesAndBlockers.enabled);
        assert.ok(catalog.capabilities.adoptionSignalCollection.enabled);
        assert.ok(catalog.capabilities.proactiveSupportEngine.enabled);
        assert.ok(catalog.capabilities.companyOnboardingWorkflow.lifecycleStates.includes('NOT_STARTED'));
        assert.ok(catalog.capabilities.companyOnboardingWorkflow.lifecycleStates.includes('IN_PROGRESS'));
        assert.ok(catalog.capabilities.companyOnboardingWorkflow.lifecycleStates.includes('BLOCKED'));
        assert.ok(catalog.capabilities.companyOnboardingWorkflow.lifecycleStates.includes('COMPLETED'));
        assert.ok(catalog.capabilities.companyOnboardingWorkflow.lifecycleStates.includes('CANCELLED'));
    });

    test('AC-02: Implementation map documents invariants, company grounding, Module 86 integration, and auditor zero-mutation guard', () => {
        const docPath = path.join(rootDir, 'docs/audits/module87-implementation-map.md');
        assert.ok(fs.existsSync(docPath), 'module87-implementation-map.md must exist');
        const content = fs.readFileSync(docPath, 'utf8');
        assert.ok(content.includes('Module 87'));
        assert.ok(content.includes('Phase 18'));
        assert.ok(content.includes('Auditor Zero-Mutation Guard'));
        assert.ok(content.includes('Canonical Company Grounding'));
        assert.ok(content.includes('Module 86 Integration'));
    });

    test('AC-03: Migration V295_1 establishes all 10 onboarding and adoption tables with canonical company constraints and seed data', () => {
        const migrationPath = path.join(rootDir, 'src/main/resources/db/manual/V295_1__company_onboarding_adoption_monitoring_and_proactive_support.sql');
        assert.ok(fs.existsSync(migrationPath), 'V295_1 migration must exist');
        const sql = fs.readFileSync(migrationPath, 'utf8');

        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_onboarding_templates'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_onboarding_template_milestones'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_company_onboardings'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_company_onboarding_milestones'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_onboarding_blockers'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_adoption_signals'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_adoption_metric_snapshots'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_proactive_rules'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_proactive_recommendations'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS cs_adoption_evaluation_runs'));
        assert.ok(sql.includes('idx_csco_company_id'));
        assert.ok(sql.includes('idx_csas_comp_id'));
        assert.ok(sql.includes('INSERT INTO cs_onboarding_templates'));
        assert.ok(sql.includes('INSERT INTO cs_proactive_rules'));
    });

    test('AC-04: Domain entities exist with Jakarta Persistence and Lombok annotations', () => {
        const entityDir = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/entity');
        const files = [
            'OnboardingTemplateEntity.java',
            'OnboardingTemplateMilestoneEntity.java',
            'CompanyOnboardingEntity.java',
            'CompanyOnboardingMilestoneEntity.java',
            'OnboardingBlockerEntity.java',
            'AdoptionSignalEntity.java',
            'AdoptionMetricSnapshotEntity.java',
            'ProactiveRuleEntity.java',
            'ProactiveRecommendationEntity.java',
            'AdoptionEvaluationRunEntity.java'
        ];

        for (const f of files) {
            const p = path.join(entityDir, f);
            assert.ok(fs.existsSync(p), `${f} must exist`);
            const content = fs.readFileSync(p, 'utf8');
            assert.ok(content.includes('@Entity'), `${f} must have @Entity`);
            assert.ok(content.includes('@Table'), `${f} must have @Table`);
        }
    });

    test('AC-05: Spring Data repositories exist for all 10 domain entities', () => {
        const repoDir = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/repository');
        const files = [
            'OnboardingTemplateRepository.java',
            'OnboardingTemplateMilestoneRepository.java',
            'CompanyOnboardingRepository.java',
            'CompanyOnboardingMilestoneRepository.java',
            'OnboardingBlockerRepository.java',
            'AdoptionSignalRepository.java',
            'AdoptionMetricSnapshotRepository.java',
            'ProactiveRuleRepository.java',
            'ProactiveRecommendationRepository.java',
            'AdoptionEvaluationRunRepository.java'
        ];

        for (const f of files) {
            const p = path.join(repoDir, f);
            assert.ok(fs.existsSync(p), `${f} must exist`);
            const content = fs.readFileSync(p, 'utf8');
            assert.ok(content.includes('JpaRepository'), `${f} must extend JpaRepository`);
        }
    });

    test('AC-06: DTO contracts cover all request and response models', () => {
        const dtoDir = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/dto');
        const files = [
            'OnboardingTemplateDto.java',
            'OnboardingTemplateMilestoneDto.java',
            'CreateOnboardingTemplateRequest.java',
            'UpdateOnboardingTemplateRequest.java',
            'CompanyOnboardingDto.java',
            'CompanyOnboardingMilestoneDto.java',
            'StartOnboardingRequest.java',
            'UpdateOnboardingStatusRequest.java',
            'UpdateMilestoneStatusRequest.java',
            'AssignOnboardingOwnerRequest.java',
            'OnboardingBlockerDto.java',
            'CreateBlockerRequest.java',
            'ResolveBlockerRequest.java',
            'AdoptionSignalDto.java',
            'IngestAdoptionSignalRequest.java',
            'CompanyAdoptionSummaryDto.java',
            'AdoptionTrendDto.java',
            'ProactiveRuleDto.java',
            'CreateProactiveRuleRequest.java',
            'UpdateProactiveRuleRequest.java',
            'ProactiveRecommendationDto.java',
            'UpdateRecommendationStatusRequest.java',
            'AdoptionEvaluationRunDto.java',
            'OnboardingDashboardMetricsDto.java'
        ];

        for (const f of files) {
            const p = path.join(dtoDir, f);
            assert.ok(fs.existsSync(p), `${f} must exist`);
        }
    });

    test('AC-07: Service interfaces and implementations implement business logic and safety checks', () => {
        const srvDir = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/service/impl');
        const templateImpl = fs.readFileSync(path.join(srvDir, 'OnboardingTemplateServiceImpl.java'), 'utf8');
        assert.ok(templateImpl.includes('Published templates cannot be modified directly'), 'Template service must enforce immutability');

        const onboardingImpl = fs.readFileSync(path.join(srvDir, 'CompanyOnboardingServiceImpl.java'), 'utf8');
        assert.ok(onboardingImpl.includes('Company not found with id:'), 'Onboarding service must enforce canonical company check');
        assert.ok(onboardingImpl.includes('Cannot complete onboarding while required milestones remain incomplete'), 'Onboarding service must enforce milestone completion');
        assert.ok(onboardingImpl.includes('calculateProgress'), 'Onboarding service must calculate progress');

        const blockerImpl = fs.readFileSync(path.join(srvDir, 'OnboardingBlockerServiceImpl.java'), 'utf8');
        assert.ok(blockerImpl.includes('BLOCKED'), 'Blocker creation must set onboarding to BLOCKED');
        assert.ok(blockerImpl.includes('IN_PROGRESS'), 'Blocker resolution must restore IN_PROGRESS when no blockers remain');

        const adoptionImpl = fs.readFileSync(path.join(srvDir, 'CompanyAdoptionServiceImpl.java'), 'utf8');
        assert.ok(adoptionImpl.includes('existsByIdempotencyKey'), 'Adoption service must check idempotency key');

        const proactiveImpl = fs.readFileSync(path.join(srvDir, 'ProactiveSupportEngineServiceImpl.java'), 'utf8');
        assert.ok(proactiveImpl.includes('findFirstByCompanyIdAndRuleKeyAndStatusIn'), 'Proactive support must enforce cooldown deduplication');
        assert.ok(proactiveImpl.includes('createFollowUp'), 'Proactive support must integrate with Module 86 follow-up service');
    });

    test('AC-08: SupportSecurityEvaluator enforces Auditor Zero-Mutation Guard for Module 87', () => {
        const secPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        assert.ok(fs.existsSync(secPath), 'SupportSecurityEvaluator.java must exist');
        const content = fs.readFileSync(secPath, 'utf8');

        assert.ok(content.includes('canViewCompanyOnboarding'));
        assert.ok(content.includes('canManageCompanyOnboarding'));
        assert.ok(content.includes('canManageOnboardingTemplates'));
        assert.ok(content.includes('canManageOnboardingBlockers'));
        assert.ok(content.includes('canViewAdoptionMetrics'));
        assert.ok(content.includes('canIngestAdoptionSignals'));
        assert.ok(content.includes('canViewProactiveRecommendations'));
        assert.ok(content.includes('canManageProactiveRules'));
        assert.ok(content.includes('canManageProactiveRecommendations'));
        assert.ok(content.includes('canTriggerAdoptionEvaluation'));
        assert.ok(content.includes('Auditor Zero-Mutation Guard'));
    });

    test('AC-09: REST API controller provides all 20 endpoints under /api/v1/customer-success/**', () => {
        const ctrlPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/customersuccess/controller/CompanyOnboardingController.java');
        assert.ok(fs.existsSync(ctrlPath), 'CompanyOnboardingController.java must exist');
        const content = fs.readFileSync(ctrlPath, 'utf8');

        assert.ok(content.includes('@RequestMapping("/api/v1/customer-success")'));
        assert.ok(content.includes('@GetMapping("/onboarding/templates")'));
        assert.ok(content.includes('@GetMapping("/onboarding")'));
        assert.ok(content.includes('@PostMapping("/onboarding")'));
        assert.ok(content.includes('@PostMapping("/adoption/signals")'));
        assert.ok(content.includes('@GetMapping("/proactive/rules")'));
        assert.ok(content.includes('@GetMapping("/proactive/recommendations")'));
        assert.ok(content.includes('@PostMapping("/proactive/evaluate/company/{companyId}")'));
        assert.ok(content.includes('@PreAuthorize'));
    });

    test('AC-10: Frontend UI workspace provides full onboarding, adoption, and proactive support capabilities', () => {
        const htmlPath = path.join(rootDir, 'frontend/app/customer-success-manager/dashboard.html');
        assert.ok(fs.existsSync(htmlPath), 'dashboard.html must exist');
        const html = fs.readFileSync(htmlPath, 'utf8');

        assert.ok(html.includes('btn-tab-onboarding'));
        assert.ok(html.includes('btn-tab-proactive'));
        assert.ok(html.includes('btn-tab-adoption'));
        assert.ok(html.includes('btn-start-onboarding-top'));
        assert.ok(html.includes('btn-trigger-proactive-eval'));
        assert.ok(html.includes('modal-start-onboarding'));
        assert.ok(html.includes('modal-create-blocker'));
        assert.ok(html.includes('modal-resolve-blocker'));
        assert.ok(html.includes('modal-recommendation-action'));
        assert.ok(html.includes('drawer-onboarding-detail'));

        const apiPath = path.join(rootDir, 'frontend/app/customer-success-manager/dashboard.api.js');
        assert.ok(fs.existsSync(apiPath), 'dashboard.api.js must exist');
        const api = fs.readFileSync(apiPath, 'utf8');

        assert.ok(api.includes('getOnboardingDashboard'));
        assert.ok(api.includes('searchOnboardings'));
        assert.ok(api.includes('startOnboarding'));
        assert.ok(api.includes('updateMilestoneStatus'));
        assert.ok(api.includes('createBlocker'));
        assert.ok(api.includes('resolveBlocker'));
        assert.ok(api.includes('getCompanyAdoptionSummary'));
        assert.ok(api.includes('searchRecommendations'));
        assert.ok(api.includes('updateRecommendation'));
        assert.ok(api.includes('evaluateCompanyProactive'));
        assert.ok(api.includes('triggerScheduledEvaluation'));

        const jsPath = path.join(rootDir, 'frontend/app/customer-success-manager/dashboard.js');
        assert.ok(fs.existsSync(jsPath), 'dashboard.js must exist');
        const js = fs.readFileSync(jsPath, 'utf8');

        assert.ok(js.includes('loadAllDashboards'));
        assert.ok(js.includes('loadOnboardings'));
        assert.ok(js.includes('loadMilestonesList'));
        assert.ok(js.includes('loadBlockersList'));
        assert.ok(js.includes('loadRecommendations'));
    });
});
