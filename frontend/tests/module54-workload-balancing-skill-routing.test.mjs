import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

test('AC-01: Architecture Catalog (workload-balancing-routing-catalog.json)', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/workload-balancing-routing-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Workload balancing catalog must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_54');
    assert.equal(catalog.name, 'Workload Balancing, Skill-Based Routing & Capacity Planning');
    assert.equal(catalog.phase, 'PHASE_11_ADVANCED_SUPPORT_ADMINISTRATION');
    assert.equal(catalog.governanceMode, 'STRICT');

    assert.ok(Array.isArray(catalog.capabilities), 'Must define capabilities');
    assert.ok(catalog.capabilities.includes('SKILL_BASED_TICKET_ROUTING'));
    assert.ok(catalog.capabilities.includes('DETERMINISTIC_CANDIDATE_RANKING'));
    assert.ok(catalog.capabilities.includes('WORKLOAD_BALANCING_ENGINE'));

    assert.ok(Array.isArray(catalog.routingOutcomes), 'Must define routing outcomes');
    assert.ok(catalog.routingOutcomes.includes('ASSIGNED'));
    assert.ok(catalog.routingOutcomes.includes('NO_ELIGIBLE_AGENT'));
    assert.ok(catalog.routingOutcomes.includes('ALL_AGENTS_AT_CAPACITY'));

    assert.ok(catalog.defaultCapacityThresholds, 'Default capacity thresholds must be configured');
    assert.equal(catalog.defaultCapacityThresholds.defaultAgentCapacity, 5);
    assert.equal(catalog.defaultCapacityThresholds.warningUtilizationPercentage, 80);
    assert.equal(catalog.defaultCapacityThresholds.criticalOverloadPercentage, 100);
});

test('AC-02: Database Migration (V265_1)', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V265_1__support_workload_balancing_and_skill_based_routing.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V265_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_routing_policies'), 'Must create support_routing_policies table');
    assert.ok(sql.includes('support_routing_decisions'), 'Must create support_routing_decisions table');
    assert.ok(sql.includes('policy_id'), 'Must define policy_id column');
    assert.ok(sql.includes('required_skills'), 'Must define required_skills column');
    assert.ok(sql.includes('minimum_proficiency'), 'Must define minimum_proficiency column');
    assert.ok(sql.includes('max_utilization_threshold'), 'Must define max_utilization_threshold column');
    assert.ok(sql.includes('top_candidate_score'), 'Must define top_candidate_score column');
    assert.ok(sql.includes('POL-TECH-ESCALATIONS'), 'Must seed POL-TECH-ESCALATIONS');
    assert.ok(sql.includes('POL-BILLING-OPERATIONS'), 'Must seed POL-BILLING-OPERATIONS');
    assert.ok(sql.includes('POL-TRUST-SAFETY'), 'Must seed POL-TRUST-SAFETY');
});

test('AC-03: Routing Policy Entity & Repository', () => {
    const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/entity/SupportRoutingPolicyEntity.java');
    const repoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/repository/SupportRoutingPolicyRepository.java');

    assert.ok(fs.existsSync(entityPath), 'SupportRoutingPolicyEntity must exist');
    assert.ok(fs.existsSync(repoPath), 'SupportRoutingPolicyRepository must exist');

    const entity = fs.readFileSync(entityPath, 'utf8');
    assert.ok(entity.includes('support_routing_policies'));
    assert.ok(entity.includes('policyId'));
    assert.ok(entity.includes('requiredSkills'));
    assert.ok(entity.includes('minimumProficiency'));
    assert.ok(entity.includes('maxUtilizationThreshold'));
    assert.ok(entity.includes('active'));

    const repo = fs.readFileSync(repoPath, 'utf8');
    assert.ok(repo.includes('findByPolicyId'));
    assert.ok(repo.includes('findByActiveTrue'));
});

test('AC-04: Routing Decision Entity & Repository', () => {
    const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/entity/SupportRoutingDecisionEntity.java');
    const repoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/repository/SupportRoutingDecisionRepository.java');

    assert.ok(fs.existsSync(entityPath), 'SupportRoutingDecisionEntity must exist');
    assert.ok(fs.existsSync(repoPath), 'SupportRoutingDecisionRepository must exist');

    const entity = fs.readFileSync(entityPath, 'utf8');
    assert.ok(entity.includes('support_routing_decisions'));
    assert.ok(entity.includes('ticketReference'));
    assert.ok(entity.includes('selectedAgentId'));
    assert.ok(entity.includes('outcome'));
    assert.ok(entity.includes('topCandidateScore'));

    const repo = fs.readFileSync(repoPath, 'utf8');
    assert.ok(repo.includes('findByTicketReferenceOrderByCreatedAtDesc'));
});

test('AC-05: Routing DTOs Definition', () => {
    const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'RoutingPolicyDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateRoutingPolicyRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'UpdateRoutingPolicyRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RoutingPolicyStatusRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RoutingDecisionRecordDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RoutingPreviewRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RoutingCandidateEvaluationDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RoutingPreviewResultDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ExecuteRoutingResultDto.java')));
});

test('AC-06: Capacity Planning DTOs Definition', () => {
    const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'CapacityPlanningSummaryDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TeamCapacityOverviewDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'QueueCapacityOverviewDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AgentCapacityDetailDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SkillCoverageReportDto.java')));
});

test('AC-07: Security Evaluator Integration & Auditor Zero-Mutation Guard', () => {
    const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    assert.ok(fs.existsSync(secPath), 'SupportSecurityEvaluator must exist');

    const sec = fs.readFileSync(secPath, 'utf8');
    assert.ok(sec.includes('canViewCapacityAndRouting'));
    assert.ok(sec.includes('canManageCapacityAndRouting'));
    assert.ok(sec.includes('isAuditorOnly'), 'Must evaluate auditor status');
    assert.ok(sec.includes('if (isAuditorOnly(principal)) return false;'), 'Auditor Zero-Mutation Guard must block mutations');
});

test('AC-08: Skill-Based Routing Service Interface', () => {
    const svcPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/service/SkillBasedRoutingService.java');
    assert.ok(fs.existsSync(svcPath), 'SkillBasedRoutingService interface must exist');

    const svc = fs.readFileSync(svcPath, 'utf8');
    assert.ok(svc.includes('listPolicies'));
    assert.ok(svc.includes('createPolicy'));
    assert.ok(svc.includes('updatePolicyStatus'));
    assert.ok(svc.includes('previewRouting'));
    assert.ok(svc.includes('executeRouting'));
    assert.ok(svc.includes('getSkillCoverage'));
    assert.ok(svc.includes('getRoutingDecisions'));
});

test('AC-09: Skill-Based Routing Service Implementation & Algorithms', () => {
    const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/service/impl/SkillBasedRoutingServiceImpl.java');
    assert.ok(fs.existsSync(implPath), 'SkillBasedRoutingServiceImpl must exist');

    const impl = fs.readFileSync(implPath, 'utf8');
    assert.ok(impl.includes('evaluateCandidates'));
    assert.ok(impl.includes('getRemainingCapacity'));
    assert.ok(impl.includes('maxUtilThreshold'));
    assert.ok(impl.includes('proficiencyBonus'));
    assert.ok(impl.includes('resolveApplicablePolicy'));
});

test('AC-10: Non-Mutating Routing Preview Contract', () => {
    const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/service/impl/SkillBasedRoutingServiceImpl.java');
    const impl = fs.readFileSync(implPath, 'utf8');

    assert.ok(impl.includes('previewRouting('));
    assert.ok(impl.includes('@Transactional(readOnly = true)'));
    assert.ok(impl.includes('evaluateCandidates'));
});

test('AC-11: Transactional Routing Execution Contract', () => {
    const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/service/impl/SkillBasedRoutingServiceImpl.java');
    const impl = fs.readFileSync(implPath, 'utf8');

    assert.ok(impl.includes('executeRouting('));
    assert.ok(impl.includes('@Transactional'));
    assert.ok(impl.includes('assignmentService.assignTicket'));
    assert.ok(impl.includes('decisionRepository.save'));
});

test('AC-12: Capacity Planning Service Interface', () => {
    const svcPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/service/CapacityPlanningService.java');
    assert.ok(fs.existsSync(svcPath), 'CapacityPlanningService interface must exist');

    const svc = fs.readFileSync(svcPath, 'utf8');
    assert.ok(svc.includes('getCapacityOverview'));
    assert.ok(svc.includes('getAgentCapacities'));
    assert.ok(svc.includes('getTeamCapacities'));
    assert.ok(svc.includes('getQueueCapacities'));
    assert.ok(svc.includes('getCapacityShortages'));
});

test('AC-13: Capacity Planning Service Implementation', () => {
    const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/service/impl/CapacityPlanningServiceImpl.java');
    assert.ok(fs.existsSync(implPath), 'CapacityPlanningServiceImpl must exist');

    const impl = fs.readFileSync(implPath, 'utf8');
    assert.ok(impl.includes('getCapacityOverview'));
    assert.ok(impl.includes('overloadedCount'));
    assert.ok(impl.includes('shortageCount'));
    assert.ok(impl.includes('overallUtil'));
    assert.ok(impl.includes('getAgentCapacities'));
    assert.ok(impl.includes('getTeamCapacities'));
    assert.ok(impl.includes('getQueueCapacities'));
});

test('AC-14: Capacity Planning REST Controller (/api/v1/support/capacity)', () => {
    const ctlPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/controller/CapacityPlanningController.java');
    assert.ok(fs.existsSync(ctlPath), 'CapacityPlanningController must exist');

    const ctl = fs.readFileSync(ctlPath, 'utf8');
    assert.ok(ctl.includes('@RequestMapping("/api/v1/support/capacity")'));
    assert.ok(ctl.includes('@GetMapping("/overview")'));
    assert.ok(ctl.includes('@GetMapping("/agents")'));
    assert.ok(ctl.includes('@GetMapping("/teams")'));
    assert.ok(ctl.includes('@GetMapping("/queues")'));
    assert.ok(ctl.includes('@GetMapping("/shortages")'));
    assert.ok(ctl.includes('@PreAuthorize("@supportSecurity.canViewCapacityAndRouting()")'));
});

test('AC-15: Skill-Based Routing REST Controller (/api/v1/support/routing)', () => {
    const ctlPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/controller/SkillBasedRoutingController.java');
    assert.ok(fs.existsSync(ctlPath), 'SkillBasedRoutingController must exist');

    const ctl = fs.readFileSync(ctlPath, 'utf8');
    assert.ok(ctl.includes('@RequestMapping("/api/v1/support/routing")'));
    assert.ok(ctl.includes('@GetMapping("/policies")'));
    assert.ok(ctl.includes('@PostMapping("/policies")'));
    assert.ok(ctl.includes('@PutMapping("/policies/{policyId}/status")'));
    assert.ok(ctl.includes('@PostMapping("/preview")'));
    assert.ok(ctl.includes('@PostMapping("/tickets/{ticketReference}/route")'));
    assert.ok(ctl.includes('@GetMapping("/skill-coverage")'));
    assert.ok(ctl.includes('@GetMapping("/decisions")'));
    assert.ok(ctl.includes('@PreAuthorize("@supportSecurity.canManageCapacityAndRouting()")'));
});

test('AC-16: Frontend Markup Integration (dashboard.html)', () => {
    const htmlPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.html');
    const html = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(html.includes('id="tab-nav-capacity"'), 'Must have tab button');
    assert.ok(html.includes('id="section-capacity"'), 'Must have section container');
    assert.ok(html.includes('id="capacity-overview-card"'), 'Must have capacity overview card');
    assert.ok(html.includes('id="capacity-kpi-grid"'), 'Must have KPI grid');
    assert.ok(html.includes('id="capacity-kpi-total-agents"'), 'Must have total agents tile');
    assert.ok(html.includes('id="capacity-kpi-utilization"'), 'Must have utilization tile');
    assert.ok(html.includes('id="agent-workload-card"'), 'Must have agent workload card');
    assert.ok(html.includes('id="team-queue-capacity-card"'), 'Must have team/queue card');
    assert.ok(html.includes('id="routing-policies-card"'), 'Must have routing policies card');
    assert.ok(html.includes('id="routing-preview-card"'), 'Must have routing preview card');
    assert.ok(html.includes('id="routing-decisions-card"'), 'Must have routing decisions card');
});

test('AC-17: Frontend API Client Endpoints (dashboard.api.js)', () => {
    const apiPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.api.js');
    const api = fs.readFileSync(apiPath, 'utf8');

    assert.ok(api.includes('getCapacityOverview('));
    assert.ok(api.includes('getAgentCapacities('));
    assert.ok(api.includes('getTeamCapacities('));
    assert.ok(api.includes('getQueueCapacities('));
    assert.ok(api.includes('getCapacityShortages('));
    assert.ok(api.includes('getRoutingPolicies('));
    assert.ok(api.includes('getRoutingPolicy('));
    assert.ok(api.includes('createRoutingPolicy('));
    assert.ok(api.includes('updateRoutingPolicy('));
    assert.ok(api.includes('updateRoutingPolicyStatus('));
    assert.ok(api.includes('getSkillCoverage('));
    assert.ok(api.includes('previewTicketRouting('));
    assert.ok(api.includes('executeTicketRouting('));
    assert.ok(api.includes('getRoutingDecisions('));

    // Named exports
    assert.ok(api.includes('export const fetchCapacityOverview'));
    assert.ok(api.includes('export const fetchAgentCapacities'));
    assert.ok(api.includes('export const fetchTeamCapacities'));
    assert.ok(api.includes('export const fetchQueueCapacities'));
    assert.ok(api.includes('export const previewTicketRouting'));
    assert.ok(api.includes('export const executeTicketRouting'));
    assert.ok(api.includes('export const fetchRoutingDecisions'));
});

test('AC-18: Frontend Controller Logic (dashboard.js)', () => {
    const jsPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.js');
    const js = fs.readFileSync(jsPath, 'utf8');

    assert.ok(js.includes('setupCapacityRoutingControls()'));
    assert.ok(js.includes('loadCapacityOverview()'));
    assert.ok(js.includes('loadAgentCapacities()'));
    assert.ok(js.includes('loadTeamCapacities()'));
    assert.ok(js.includes('loadQueueCapacities()'));
    assert.ok(js.includes('loadRoutingPolicies()'));
    assert.ok(js.includes('runRoutingPreview()'));
    assert.ok(js.includes('executeTicketRoutingAction()'));
    assert.ok(js.includes('loadRoutingDecisions()'));
});

test('AC-19: Frontend Auditor Zero-Mutation Guard Verification', () => {
    const jsPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.js');
    const js = fs.readFileSync(jsPath, 'utf8');

    assert.ok(js.includes('promptCreateRoutingPolicy()'));
    assert.ok(js.includes('executeTicketRoutingAction()'));

    // Check that Auditor Zero-Mutation Guard alert is triggered
    assert.ok(js.includes('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)'));
});

test('AC-20: Zero Mock Policy & Authoritative System Integration', () => {
    const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workload/service/impl/SkillBasedRoutingServiceImpl.java');
    const impl = fs.readFileSync(implPath, 'utf8');

    assert.ok(!impl.includes('// mock'), 'Must not contain mock comments');
    assert.ok(impl.includes('ticketService.findTicketByReference'), 'Must look up authoritative tickets');
    assert.ok(impl.includes('availabilityService'), 'Must read live agent availability');
    assert.ok(impl.includes('skillService'), 'Must verify actual agent skills');
    assert.ok(impl.includes('policyRepository'), 'Must evaluate configured database policies');
});
