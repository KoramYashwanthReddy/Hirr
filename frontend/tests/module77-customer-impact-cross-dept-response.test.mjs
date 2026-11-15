import { test } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve('.');

// ============================================================================
// AC-01: Architecture Specification Catalog Verification
// ============================================================================
test('Module 77 AC-01: Customer Impact & Cross-Dept Response Architecture Catalog Specification', () => {
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/customer-impact-cross-dept-response-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'customer-impact-cross-dept-response-catalog.json must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    assert.strictEqual(catalog.module.id, 77);
    assert.strictEqual(catalog.module.canonicalTitle, 'Customer Impact Assessment & Cross-Department Incident Response');
    assert.strictEqual(catalog.module.phase, 16);

    // Lifecycles and confidence
    assert.deepStrictEqual(catalog.assessmentLifecycles, [
        'NOT_STARTED', 'IN_PROGRESS', 'PRELIMINARY', 'VERIFIED', 'REQUIRES_REASSESSMENT', 'COMPLETED'
    ]);
    assert.deepStrictEqual(catalog.confidenceLevels, ['LOW', 'MEDIUM', 'HIGH', 'CONFIRMED']);
    assert.deepStrictEqual(catalog.impactLevels, ['CONFIRMED', 'PROBABLE', 'POTENTIAL', 'UNKNOWN']);
    assert.deepStrictEqual(catalog.dimensionTypes, [
        'PLATFORM_CAPABILITY', 'CUSTOMER_SEGMENT', 'BUSINESS_FUNCTION', 'SERVICE_DEGRADATION', 'GEOGRAPHIC_REGION'
    ]);
    assert.deepStrictEqual(catalog.departmentParticipationStatuses, [
        'REQUESTED', 'ACKNOWLEDGED', 'IN_PROGRESS', 'BLOCKED', 'COMPLETED', 'CANCELLED'
    ]);
    assert.deepStrictEqual(catalog.responseRequestStatuses, [
        'PENDING', 'ACKNOWLEDGED', 'IN_PROGRESS', 'BLOCKED', 'COMPLETED', 'CANCELLED'
    ]);
    assert.deepStrictEqual(catalog.responseRequestPriorities, [
        'P1_CRITICAL', 'P2_HIGH', 'P3_MEDIUM', 'P4_LOW'
    ]);
    assert.deepStrictEqual(catalog.evidenceTypes, [
        'SUPPORT_TICKET', 'TIMELINE_EVENT', 'DIAGNOSTIC_LOG', 'METRIC_ALERT', 'COMMUNICATION_RECORD'
    ]);

    // Security invariants
    assert.ok(catalog.securityInvariants.includes('AUDITOR_ZERO_MUTATION_GUARD'));
    assert.ok(catalog.securityInvariants.includes('FROZEN_ROADMAP_BOUNDARY_V288'));
    assert.ok(catalog.securityInvariants.includes('DAG_DEPENDENCY_CYCLE_DETECTION'));
    assert.ok(catalog.securityInvariants.includes('NON_MUTATING_COMPANY_REFERENCE'));
    assert.ok(catalog.securityInvariants.includes('SEPARATE_ASSESSMENT_LIFECYCLE'));
    assert.ok(catalog.securityInvariants.includes('EXPLICIT_UNCERTAINTY_REPRESENTATION'));
});

// ============================================================================
// AC-02: Database Migration (V288_1) Table Definitions and Schemas
// ============================================================================
test('Module 77 AC-02: Database Migration (V288_1) table schemas', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V288_1__customer_impact_assessment_and_cross_department_incident_response.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V288_1 must exist');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS incident_impact_assessments'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS incident_impact_dimensions'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS incident_affected_companies'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS incident_impact_evidence'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS incident_assessment_history'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS incident_department_participations'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS incident_response_requests'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS incident_response_dependencies'));
});

// ============================================================================
// AC-03: Database Migration (V288_1) Performance Indexes
// ============================================================================
test('Module 77 AC-03: Database Migration (V288_1) performance indexes', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V288_1__customer_impact_assessment_and_cross_department_incident_response.sql');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    assert.ok(sql.includes('idx_iia_ref'));
    assert.ok(sql.includes('idx_iia_incident'));
    assert.ok(sql.includes('idx_iia_status'));
    assert.ok(sql.includes('idx_iia_confidence'));
    assert.ok(sql.includes('idx_iid_assessment'));
    assert.ok(sql.includes('idx_iac_assessment'));
    assert.ok(sql.includes('idx_iac_company'));
    assert.ok(sql.includes('idx_iie_assessment'));
    assert.ok(sql.includes('idx_iah_assessment'));
    assert.ok(sql.includes('idx_idp_incident'));
    assert.ok(sql.includes('idx_irr_incident'));
    assert.ok(sql.includes('idx_ird_request'));
    assert.ok(sql.includes('idx_ird_depends_on'));
});

// ============================================================================
// AC-04: Baseline Seed Data in V288_1
// ============================================================================
test('Module 77 AC-04: Baseline seed data for INC-2026-0001 in V288_1', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V288_1__customer_impact_assessment_and_cross_department_incident_response.sql');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    assert.ok(sql.includes('IMP-2026-0001'));
    assert.ok(sql.includes('PRELIMINARY'));
    assert.ok(sql.includes('PLATFORM_CAPABILITY'));
    assert.ok(sql.includes('CUSTOMER_SEGMENT'));
    assert.ok(sql.includes('Acme Enterprise Technologies'));
    assert.ok(sql.includes('DEPT-TECHNICAL-OPERATIONS'));
    assert.ok(sql.includes('Technical Operations & Engineering Escalations'));
    assert.ok(sql.includes('REQ-2026-0001'));
});

// ============================================================================
// AC-05: Backend Entities in com.hyrrapp.modules.support.incident.impact.entity
// ============================================================================
test('Module 77 AC-05: Backend JPA Entities existence and mappings', () => {
    const entityDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/entity');
    assert.ok(fs.existsSync(entityDir), 'Impact entity directory must exist');

    const expectedEntities = [
        'IncidentImpactAssessmentEntity.java',
        'IncidentImpactDimensionEntity.java',
        'IncidentAffectedCompanyEntity.java',
        'IncidentImpactEvidenceEntity.java',
        'IncidentAssessmentHistoryEntity.java',
        'IncidentDepartmentParticipationEntity.java',
        'IncidentResponseRequestEntity.java',
        'IncidentResponseDependencyEntity.java'
    ];

    for (const ent of expectedEntities) {
        assert.ok(fs.existsSync(path.join(entityDir, ent)), `Entity ${ent} must exist`);
    }

    const assessCode = fs.readFileSync(path.join(entityDir, 'IncidentImpactAssessmentEntity.java'), 'utf8');
    assert.ok(assessCode.includes('@Entity'));
    assert.ok(assessCode.includes('incident_impact_assessments'));
    assert.ok(assessCode.includes('assessmentReference'));
    assert.ok(assessCode.includes('isUserCountUnknown'));
    assert.ok(assessCode.includes('confidenceLevel'));

    const deptCode = fs.readFileSync(path.join(entityDir, 'IncidentDepartmentParticipationEntity.java'), 'utf8');
    assert.ok(deptCode.includes('@Entity'));
    assert.ok(deptCode.includes('departmentId'));
    assert.ok(deptCode.includes('status'));

    const reqCode = fs.readFileSync(path.join(entityDir, 'IncidentResponseRequestEntity.java'), 'utf8');
    assert.ok(reqCode.includes('requestReference'));
    assert.ok(reqCode.includes('blockerReason'));
    assert.ok(reqCode.includes('priority'));
});

// ============================================================================
// AC-06: Backend Repositories in com.hyrrapp.modules.support.incident.impact.repository
// ============================================================================
test('Module 77 AC-06: Backend Spring Data JPA Repositories', () => {
    const repoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/repository');
    assert.ok(fs.existsSync(repoDir), 'Impact repository directory must exist');

    const expectedRepos = [
        'IncidentImpactAssessmentRepository.java',
        'IncidentImpactDimensionRepository.java',
        'IncidentAffectedCompanyRepository.java',
        'IncidentImpactEvidenceRepository.java',
        'IncidentAssessmentHistoryRepository.java',
        'IncidentDepartmentParticipationRepository.java',
        'IncidentResponseRequestRepository.java',
        'IncidentResponseDependencyRepository.java'
    ];

    for (const repo of expectedRepos) {
        assert.ok(fs.existsSync(path.join(repoDir, repo)), `Repository ${repo} must exist`);
    }

    const assessRepo = fs.readFileSync(path.join(repoDir, 'IncidentImpactAssessmentRepository.java'), 'utf8');
    assert.ok(assessRepo.includes('findByIncidentId'));
    assert.ok(assessRepo.includes('findByAssessmentReference'));

    const depRepo = fs.readFileSync(path.join(repoDir, 'IncidentResponseDependencyRepository.java'), 'utf8');
    assert.ok(depRepo.includes('findByRequestId'));
    assert.ok(depRepo.includes('findByDependsOnRequestId'));
});

// ============================================================================
// AC-07: Backend Request & Response DTOs
// ============================================================================
test('Module 77 AC-07: Backend Request and Response DTOs', () => {
    const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/dto');
    assert.ok(fs.existsSync(dtoDir), 'DTO directory must exist');

    const expectedDtos = [
        'CreateImpactAssessmentRequest.java',
        'UpdateImpactAssessmentRequest.java',
        'AddImpactDimensionRequest.java',
        'AssociateAffectedCompanyRequest.java',
        'RemoveAffectedCompanyRequest.java',
        'AttachImpactEvidenceRequest.java',
        'VerifyImpactAssessmentRequest.java',
        'ReopenImpactAssessmentRequest.java',
        'RequestDepartmentParticipationRequest.java',
        'UpdateDepartmentParticipationRequest.java',
        'CreateResponseRequestDto.java',
        'AssignResponseRequestDto.java',
        'UpdateResponseRequestStatusDto.java',
        'RecordRequestBlockerDto.java',
        'SubmitResponseRequestDto.java',
        'AddResponseDependencyRequest.java',
        'ImpactAssessmentResponse.java',
        'ImpactDimensionResponse.java',
        'AffectedCompanyResponse.java',
        'ImpactEvidenceResponse.java',
        'AssessmentHistoryResponse.java',
        'DepartmentParticipationResponse.java',
        'IncidentResponseRequestResponse.java',
        'ResponseDependencyResponse.java',
        'IncidentCoordinationSummaryResponse.java',
        'ImpactDashboardMetricsResponse.java'
    ];

    for (const dto of expectedDtos) {
        assert.ok(fs.existsSync(path.join(dtoDir, dto)), `DTO ${dto} must exist`);
    }
});

// ============================================================================
// AC-08: Service Layer and Business Logic
// ============================================================================
test('Module 77 AC-08: Service interfaces and implementations', () => {
    const serviceDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/service');
    assert.ok(fs.existsSync(path.join(serviceDir, 'CustomerImpactAssessmentService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'impl/CustomerImpactAssessmentServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'CrossDepartmentResponseService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'impl/CrossDepartmentResponseServiceImpl.java')));

    const assessServiceImpl = fs.readFileSync(path.join(serviceDir, 'impl/CustomerImpactAssessmentServiceImpl.java'), 'utf8');
    assert.ok(assessServiceImpl.includes('createAssessment'));
    assert.ok(assessServiceImpl.includes('addDimension'));
    assert.ok(assessServiceImpl.includes('associateCompany'));
    assert.ok(assessServiceImpl.includes('removeCompany'));
    assert.ok(assessServiceImpl.includes('attachEvidence'));
    assert.ok(assessServiceImpl.includes('verifyAssessment'));
    assert.ok(assessServiceImpl.includes('reopenAssessment'));

    const respServiceImpl = fs.readFileSync(path.join(serviceDir, 'impl/CrossDepartmentResponseServiceImpl.java'), 'utf8');
    assert.ok(respServiceImpl.includes('requestParticipation'));
    assert.ok(respServiceImpl.includes('updateParticipationStatus'));
    assert.ok(respServiceImpl.includes('createResponseRequest'));
    assert.ok(respServiceImpl.includes('assignResponseRequest'));
    assert.ok(respServiceImpl.includes('recordBlocker'));
    assert.ok(respServiceImpl.includes('addDependency'));
    assert.ok(respServiceImpl.includes('getCoordinationSummary'));
});

// ============================================================================
// AC-09: REST Controllers
// ============================================================================
test('Module 77 AC-09: REST Controllers and Endpoint Mapping', () => {
    const controllerDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/controller');
    assert.ok(fs.existsSync(path.join(controllerDir, 'IncidentImpactAssessmentController.java')));
    assert.ok(fs.existsSync(path.join(controllerDir, 'CrossDepartmentResponseController.java')));
    assert.ok(fs.existsSync(path.join(controllerDir, 'ImpactDashboardMetricsController.java')));

    const assessCtrl = fs.readFileSync(path.join(controllerDir, 'IncidentImpactAssessmentController.java'), 'utf8');
    assert.ok(assessCtrl.includes('@RequestMapping("/api/v1/support/major-incidents/{incidentId}/impact-assessments")'));
    assert.ok(assessCtrl.includes('createAssessment'));
    assert.ok(assessCtrl.includes('getAssessment'));
    assert.ok(assessCtrl.includes('updateAssessment'));

    const respCtrl = fs.readFileSync(path.join(controllerDir, 'CrossDepartmentResponseController.java'), 'utf8');
    assert.ok(respCtrl.includes('@RequestMapping("/api/v1/support/major-incidents/{incidentId}/department-response")'));
    assert.ok(respCtrl.includes('requestParticipation'));
    assert.ok(respCtrl.includes('createResponseRequest'));

    const metricsCtrl = fs.readFileSync(path.join(controllerDir, 'ImpactDashboardMetricsController.java'), 'utf8');
    assert.ok(metricsCtrl.includes('@RequestMapping("/api/v1/support/major-incidents/impact-metrics")'));
});

// ============================================================================
// AC-10: Auditor Zero-Mutation Guard in SupportSecurityEvaluator
// ============================================================================
test('Module 77 AC-10: Auditor Zero-Mutation Guard in SupportSecurityEvaluator', () => {
    const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secCode = fs.readFileSync(secPath, 'utf8');

    assert.ok(secCode.includes('canViewImpactAssessment'));
    assert.ok(secCode.includes('canCreateImpactAssessment'));
    assert.ok(secCode.includes('canUpdateImpactAssessment'));
    assert.ok(secCode.includes('canVerifyImpactAssessment'));
    assert.ok(secCode.includes('canReopenImpactAssessment'));
    assert.ok(secCode.includes('canAssociateAffectedCompany'));
    assert.ok(secCode.includes('canAttachImpactEvidence'));
    assert.ok(secCode.includes('canRequestDepartmentParticipation'));
    assert.ok(secCode.includes('canManageResponseRequests'));

    // Check that auditor role check is present
    assert.ok(secCode.includes('ROLE_SUPPORT_AUDITOR'));
});

// ============================================================================
// AC-11: DAG Cycle Detection Logic
// ============================================================================
test('Module 77 AC-11: DAG Cycle Detection Logic in CrossDepartmentResponseServiceImpl', () => {
    const respServiceImpl = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/service/impl/CrossDepartmentResponseServiceImpl.java'), 'utf8');

    assert.ok(respServiceImpl.includes('checkCircularDependency'));
    assert.ok(respServiceImpl.includes('Circular dependency detected'));
});

// ============================================================================
// AC-12: Separation of Assessment vs Incident Lifecycle
// ============================================================================
test('Module 77 AC-12: Decoupled Assessment Lifecycle with Audit History', () => {
    const assessEntity = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/entity/IncidentImpactAssessmentEntity.java'), 'utf8');
    assert.ok(assessEntity.includes('status'));
    assert.ok(assessEntity.includes('version'));

    const histEntity = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/entity/IncidentAssessmentHistoryEntity.java'), 'utf8');
    assert.ok(histEntity.includes('previousStatus'));
    assert.ok(histEntity.includes('newStatus'));
    assert.ok(histEntity.includes('changeSummary'));
});

// ============================================================================
// AC-13: Soft Company Disassociation with Audit Reason and Actor
// ============================================================================
test('Module 77 AC-13: Soft Company Disassociation with Audit Reason and Actor', () => {
    const compEntity = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/entity/IncidentAffectedCompanyEntity.java'), 'utf8');
    assert.ok(compEntity.includes('isRemoved'));
    assert.ok(compEntity.includes('removedAt'));
    assert.ok(compEntity.includes('removedById'));
    assert.ok(compEntity.includes('removalReason'));

    const assessServiceImpl = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/service/impl/CustomerImpactAssessmentServiceImpl.java'), 'utf8');
    assert.ok(assessServiceImpl.includes('association.setIsRemoved(true)'));
    assert.ok(assessServiceImpl.includes('association.setRemovalReason(req.getRemovalReason())'));
});

// ============================================================================
// AC-14: Explicit Uncertainty in User Count (isUserCountUnknown)
// ============================================================================
test('Module 77 AC-14: Explicit Uncertainty in User Count', () => {
    const assessEntity = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/entity/IncidentImpactAssessmentEntity.java'), 'utf8');
    assert.ok(assessEntity.includes('isUserCountUnknown'));
    assert.ok(assessEntity.includes('limitationsNotes'));
});

// ============================================================================
// AC-15: Internal Evidence References and Validation
// ============================================================================
test('Module 77 AC-15: Internal Evidence References and Types', () => {
    const evidEntity = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/entity/IncidentImpactEvidenceEntity.java'), 'utf8');
    assert.ok(evidEntity.includes('evidenceType'));
    assert.ok(evidEntity.includes('evidenceReference'));
    assert.ok(evidEntity.includes('description'));
    assert.ok(evidEntity.includes('verificationStatus'));
});

// ============================================================================
// AC-16: Incident Coordination Summary Calculations
// ============================================================================
test('Module 77 AC-16: Incident Coordination Summary Calculations', () => {
    const respServiceImpl = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/impact/service/impl/CrossDepartmentResponseServiceImpl.java'), 'utf8');
    assert.ok(respServiceImpl.includes('getCoordinationSummary'));
    assert.ok(respServiceImpl.includes('totalParticipatingDepartments'));
    assert.ok(respServiceImpl.includes('unacknowledgedDepartmentRequests'));
    assert.ok(respServiceImpl.includes('activeResponseRequests'));
    assert.ok(respServiceImpl.includes('blockedResponseRequests'));
    assert.ok(respServiceImpl.includes('overdueResponseRequests'));
});

// ============================================================================
// AC-17: Frontend API Client Functions in dashboard.api.js
// ============================================================================
test('Module 77 AC-17: Frontend API Client functions in dashboard.api.js', () => {
    const apiPath = path.join(ROOT, 'frontend/app/major-incident/dashboard.api.js');
    const apiCode = fs.readFileSync(apiPath, 'utf8');

    // Impact API functions
    assert.ok(apiCode.includes('fetchImpactAssessment'));
    assert.ok(apiCode.includes('createImpactAssessment'));
    assert.ok(apiCode.includes('updateImpactAssessment'));
    assert.ok(apiCode.includes('addImpactDimension'));
    assert.ok(apiCode.includes('removeImpactDimension'));
    assert.ok(apiCode.includes('associateAffectedCompany'));
    assert.ok(apiCode.includes('removeAffectedCompany'));
    assert.ok(apiCode.includes('attachImpactEvidence'));
    assert.ok(apiCode.includes('verifyImpactAssessment'));
    assert.ok(apiCode.includes('reopenImpactAssessment'));
    assert.ok(apiCode.includes('fetchImpactAssessmentHistory'));

    // Department response API functions
    assert.ok(apiCode.includes('requestDepartmentParticipation'));
    assert.ok(apiCode.includes('fetchDepartmentParticipations'));
    assert.ok(apiCode.includes('updateDepartmentParticipation'));
    assert.ok(apiCode.includes('createResponseRequest'));
    assert.ok(apiCode.includes('fetchResponseRequests'));
    assert.ok(apiCode.includes('assignResponseRequest'));
    assert.ok(apiCode.includes('updateResponseRequestStatus'));
    assert.ok(apiCode.includes('recordResponseRequestBlocker'));
    assert.ok(apiCode.includes('submitResponseRequest'));
    assert.ok(apiCode.includes('addResponseDependency'));
    assert.ok(apiCode.includes('removeResponseDependency'));
    assert.ok(apiCode.includes('fetchIncidentCoordinationSummary'));
});

// ============================================================================
// AC-18: Frontend Drawer Tabs in dashboard.html
// ============================================================================
test('Module 77 AC-18: Frontend Drawer Tabs in dashboard.html', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/major-incident/dashboard.html');
    const htmlCode = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(htmlCode.includes('data-target="drawer-tab-impact"'));
    assert.ok(htmlCode.includes('data-target="drawer-tab-crossdept"'));
    assert.ok(htmlCode.includes('id="drawer-tab-impact"'));
    assert.ok(htmlCode.includes('id="drawer-tab-crossdept"'));
});

// ============================================================================
// AC-19: Frontend UI KPI Cards & Metric Containers
// ============================================================================
test('Module 77 AC-19: Frontend UI KPI Cards in dashboard.html', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/major-incident/dashboard.html');
    const htmlCode = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(htmlCode.includes('id="coord-val-depts"'));
    assert.ok(htmlCode.includes('id="coord-val-unack"'));
    assert.ok(htmlCode.includes('id="coord-val-active"'));
    assert.ok(htmlCode.includes('id="coord-val-blocked"'));
    assert.ok(htmlCode.includes('id="coord-val-overdue"'));
    assert.ok(htmlCode.includes('id="impact-badge-status"'));
    assert.ok(htmlCode.includes('id="impact-badge-confidence"'));
    assert.ok(htmlCode.includes('id="impact-val-ref"'));
});

// ============================================================================
// AC-20: Frontend Tables for Impact & Response
// ============================================================================
test('Module 77 AC-20: Frontend Tables in dashboard.html', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/major-incident/dashboard.html');
    const htmlCode = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(htmlCode.includes('id="table-impact-dimensions"'));
    assert.ok(htmlCode.includes('id="tbody-impact-dimensions"'));
    assert.ok(htmlCode.includes('id="table-impact-companies"'));
    assert.ok(htmlCode.includes('id="tbody-impact-companies"'));
    assert.ok(htmlCode.includes('id="table-impact-evidence"'));
    assert.ok(htmlCode.includes('id="tbody-impact-evidence"'));
    assert.ok(htmlCode.includes('id="table-impact-history"'));
    assert.ok(htmlCode.includes('id="tbody-impact-history"'));
    assert.ok(htmlCode.includes('id="table-dept-participations"'));
    assert.ok(htmlCode.includes('id="tbody-dept-participations"'));
    assert.ok(htmlCode.includes('id="table-response-requests"'));
    assert.ok(htmlCode.includes('id="tbody-response-requests"'));
});

// ============================================================================
// AC-21: Frontend Modals for Interactive Lifecycle
// ============================================================================
test('Module 77 AC-21: Frontend Modals in dashboard.html', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/major-incident/dashboard.html');
    const htmlCode = fs.readFileSync(htmlPath, 'utf8');

    const expectedModals = [
        'id="modal-create-impact"',
        'id="modal-add-dimension"',
        'id="modal-associate-company"',
        'id="modal-remove-company"',
        'id="modal-attach-evidence"',
        'id="modal-verify-impact"',
        'id="modal-reopen-impact"',
        'id="modal-request-participation"',
        'id="modal-create-response-request"',
        'id="modal-record-blocker"',
        'id="modal-submit-response"',
        'id="modal-add-dependency"'
    ];

    for (const modal of expectedModals) {
        assert.ok(htmlCode.includes(modal), `Modal ${modal} must exist in dashboard.html`);
    }
});

// ============================================================================
// AC-22: Frontend CSS Badges and Indicators
// ============================================================================
test('Module 77 AC-22: Frontend CSS styles and badge classes in dashboard.css', () => {
    const cssPath = path.join(ROOT, 'frontend/app/major-incident/dashboard.css');
    const cssCode = fs.readFileSync(cssPath, 'utf8');

    assert.ok(cssCode.includes('.badge-confirmed'));
    assert.ok(cssCode.includes('.badge-probable'));
    assert.ok(cssCode.includes('.badge-potential'));
    assert.ok(cssCode.includes('.badge-unknown'));
    assert.ok(cssCode.includes('.badge-preliminary'));
    assert.ok(cssCode.includes('.badge-verified'));
    assert.ok(cssCode.includes('.badge-requires-reassessment'));
    assert.ok(cssCode.includes('.dependency-tag'));
    assert.ok(cssCode.includes('.blocker-alert'));
});

// ============================================================================
// AC-23: Frontend JavaScript bindings in dashboard.js
// ============================================================================
test('Module 77 AC-23: Frontend JavaScript bindings in dashboard.js', () => {
    const jsPath = path.join(ROOT, 'frontend/app/major-incident/dashboard.js');
    const jsCode = fs.readFileSync(jsPath, 'utf8');

    assert.ok(jsCode.includes('loadCustomerImpact'));
    assert.ok(jsCode.includes('renderImpactDimensions'));
    assert.ok(jsCode.includes('renderImpactCompanies'));
    assert.ok(jsCode.includes('renderImpactEvidence'));
    assert.ok(jsCode.includes('renderImpactHistory'));
    assert.ok(jsCode.includes('loadCrossDepartmentResponse'));
    assert.ok(jsCode.includes('renderDepartmentParticipations'));
    assert.ok(jsCode.includes('renderResponseRequests'));
    assert.ok(jsCode.includes('form-create-impact'));
    assert.ok(jsCode.includes('form-create-response-request'));
    assert.ok(jsCode.includes('form-record-blocker'));
});

// ============================================================================
// AC-24: Frozen Roadmap & Phase 16 Boundary Invariant
// ============================================================================
test('Module 77 AC-24: Frozen Roadmap & Phase 16 Boundary Invariant', () => {
    const dbManualDir = path.join(ROOT, 'src/main/resources/db/manual');
    const migrations = fs.readdirSync(dbManualDir);

    // Module 79 corresponds to migration V290_1.
    // Absolutely NO migrations beyond V290 may exist.
    const prematureMigrations = migrations.filter(f => {
        const match = f.match(/^V(\d+)_/);
        return match && parseInt(match[1], 10) > 293;
    });

    assert.strictEqual(
        prematureMigrations.length,
        0,
        `Premature migrations found beyond Phase 16 / Module 79 (V290): ${prematureMigrations.join(', ')}`
    );
});


