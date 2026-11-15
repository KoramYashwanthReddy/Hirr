import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

test('AC-01: Support Administration Architecture Catalog (support-admin-catalog.json)', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/support-admin-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Support admin catalog must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_51');
    assert.equal(catalog.name, 'Support Administration Service & Centralized Configuration Governance');
    assert.equal(catalog.phase, 'PHASE_11_ADVANCED_SUPPORT_ADMINISTRATION');
    assert.equal(catalog.governanceMode, 'STRICT');
    assert.ok(Array.isArray(catalog.domains), 'Domains array required');
    assert.equal(catalog.domains.length, 10, 'Must define exactly 10 canonical domains');

    const domainCodes = catalog.domains.map(d => d.domainCode);
    assert.ok(domainCodes.includes('SLA_POLICIES'), 'SLA_POLICIES domain required');
    assert.ok(domainCodes.includes('BUSINESS_HOURS'), 'BUSINESS_HOURS domain required');
    assert.ok(domainCodes.includes('HOLIDAY_CALENDARS'), 'HOLIDAY_CALENDARS domain required');
    assert.ok(domainCodes.includes('ESCALATION_POLICIES'), 'ESCALATION_POLICIES domain required');
    assert.ok(domainCodes.includes('TICKET_CATEGORIES'), 'TICKET_CATEGORIES domain required');
    assert.ok(domainCodes.includes('PRIORITY_SEVERITY'), 'PRIORITY_SEVERITY domain required');
    assert.ok(domainCodes.includes('SUPPORT_QUEUES'), 'SUPPORT_QUEUES domain required');
    assert.ok(domainCodes.includes('SUPPORT_TEAMS'), 'SUPPORT_TEAMS domain required');
    assert.ok(domainCodes.includes('IDENTITY_RESOLUTION'), 'IDENTITY_RESOLUTION domain required');
    assert.ok(domainCodes.includes('DELIVERY_POLICIES'), 'DELIVERY_POLICIES domain required');
});

test('AC-02: Support Administration Database Migration (V262_1)', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V262_1__support_admin_configuration_governance.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V262_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_admin_domain_registry'), 'Must create support_admin_domain_registry');
    assert.ok(sql.includes('support_admin_audit_logs'), 'Must create support_admin_audit_logs');
    assert.ok(sql.includes('domain_code'), 'Must define domain_code column');
    assert.ok(sql.includes('owning_service'), 'Must define owning_service column');
    assert.ok(sql.includes('diff_summary'), 'Must store diff summary in audit logs');
    assert.ok(sql.includes('SLA_POLICIES'), 'Must seed SLA_POLICIES');
    assert.ok(sql.includes('BUSINESS_HOURS'), 'Must seed BUSINESS_HOURS');
});

test('AC-03: Configuration Governance Domain Models & DTOs', () => {
    const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/admin/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SupportConfigurationDomain.java')), 'SupportConfigurationDomain exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'ConfigScopeType.java')), 'ConfigScopeType exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'ConfigurationDomainMetadataDto.java')), 'ConfigurationDomainMetadataDto exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SupportAdminAuditLogDto.java')), 'SupportAdminAuditLogDto exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SupportAdminOverviewDto.java')), 'SupportAdminOverviewDto exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SupportConfigValidationRequest.java')), 'SupportConfigValidationRequest exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SupportConfigValidationResultDto.java')), 'SupportConfigValidationResultDto exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'CentralizedConfigOperationRequest.java')), 'CentralizedConfigOperationRequest exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'CentralizedConfigOperationResultDto.java')), 'CentralizedConfigOperationResultDto exists');
});

test('AC-04: Support Administration Configuration Service Definition & Implementation', () => {
    const serviceInterface = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/admin/service/SupportAdminConfigurationService.java');
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/admin/service/impl/SupportAdminConfigurationServiceImpl.java');

    assert.ok(fs.existsSync(serviceInterface), 'Service interface must exist');
    assert.ok(fs.existsSync(serviceImpl), 'Service implementation must exist');

    const implContent = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(implContent.includes('getOverview('), 'getOverview method must be implemented');
    assert.ok(implContent.includes('listDomains('), 'listDomains method must be implemented');
    assert.ok(implContent.includes('getDomainMetadata('), 'getDomainMetadata method must be implemented');
    assert.ok(implContent.includes('validateConfiguration('), 'validateConfiguration method must be implemented');
    assert.ok(implContent.includes('executeOperation('), 'executeOperation method must be implemented');
    assert.ok(implContent.includes('getAuditLogs('), 'getAuditLogs method must be implemented');
});

test('AC-05: Centralized Configuration Governance REST Controller', () => {
    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/admin/controller/SupportAdminConfigurationController.java');
    assert.ok(fs.existsSync(controllerPath), 'Controller must exist');

    const code = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(code.includes('@RequestMapping("/api/v1/support/admin/config")'), 'Base mapping must be /api/v1/support/admin/config');
    assert.ok(code.includes('@GetMapping("/overview")'), 'Endpoint /overview required');
    assert.ok(code.includes('@GetMapping("/domains")'), 'Endpoint /domains required');
    assert.ok(code.includes('@GetMapping("/domains/{domainCode}")'), 'Endpoint /domains/{domainCode} required');
    assert.ok(code.includes('@PostMapping("/validate")'), 'Endpoint /validate required');
    assert.ok(code.includes('@PostMapping("/operations")'), 'Endpoint /operations required');
    assert.ok(code.includes('@GetMapping("/audit")'), 'Endpoint /audit required');
});

test('AC-06: Security Evaluator Integration & Auditor Zero-Mutation Guard', () => {
    const securityEvaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const content = fs.readFileSync(securityEvaluatorPath, 'utf8');

    assert.ok(content.includes('canViewSupportAdmin('), 'canViewSupportAdmin security method required');
    assert.ok(content.includes('canManageSupportAdmin('), 'canManageSupportAdmin security method required');
    assert.ok(content.includes('canValidateSupportConfig('), 'canValidateSupportConfig security method required');
    assert.ok(content.includes('canExecuteSupportAdminOperation('), 'canExecuteSupportAdminOperation security method required');
    assert.ok(content.includes('ROLE_SUPPORT_QUALITY_AUDITOR'), 'Auditor Zero-Mutation Guard must check ROLE_SUPPORT_QUALITY_AUDITOR');
});

test('AC-07: Centralized Configuration Domain Registry (10 canonical domains)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/admin/service/impl/SupportAdminConfigurationServiceImpl.java');
    const content = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(content.includes('SLA_POLICIES'), 'SLA_POLICIES registered');
    assert.ok(content.includes('BUSINESS_HOURS'), 'BUSINESS_HOURS registered');
    assert.ok(content.includes('HOLIDAY_CALENDARS'), 'HOLIDAY_CALENDARS registered');
    assert.ok(content.includes('ESCALATION_POLICIES'), 'ESCALATION_POLICIES registered');
    assert.ok(content.includes('TICKET_CATEGORIES'), 'TICKET_CATEGORIES registered');
    assert.ok(content.includes('PRIORITY_SEVERITY'), 'PRIORITY_SEVERITY registered');
    assert.ok(content.includes('SUPPORT_QUEUES'), 'SUPPORT_QUEUES registered');
    assert.ok(content.includes('SUPPORT_TEAMS'), 'SUPPORT_TEAMS registered');
    assert.ok(content.includes('IDENTITY_RESOLUTION'), 'IDENTITY_RESOLUTION registered');
    assert.ok(content.includes('DELIVERY_POLICIES'), 'DELIVERY_POLICIES registered');
});

test('AC-08: Support Administration Overview & System Status', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/admin/service/impl/SupportAdminConfigurationServiceImpl.java');
    const content = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(content.includes('SupportAdminOverviewDto.builder()'), 'Constructs overview DTO');
    assert.ok(content.includes('.totalDomainsCount('), 'Populates total domains count');
    assert.ok(content.includes('.accessibleDomainsCount('), 'Populates accessible domains count');
    assert.ok(content.includes('.systemStatus('), 'Populates system status');
    assert.ok(content.includes('.recentAuditChanges('), 'Populates recent audit changes');
});

test('AC-09: Pre-Commit Configuration Validator Contract', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/admin/service/impl/SupportAdminConfigurationServiceImpl.java');
    const content = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(content.includes('validateConfiguration('), 'validateConfiguration exists');
    assert.ok(content.includes('targetMinutes'), 'Checks target minutes');
    assert.ok(content.includes('conflictDetected'), 'Detects rule conflicts');
    assert.ok(content.includes('conflictDetails'), 'Provides conflict details');
});

test('AC-10: Centralized Configuration Operation Execution (ACTIVATE / DEACTIVATE)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/admin/service/impl/SupportAdminConfigurationServiceImpl.java');
    const content = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(content.includes('executeOperation('), 'executeOperation exists');
    assert.ok(content.includes('ACTIVATE'), 'Handles ACTIVATE operation');
    assert.ok(content.includes('DEACTIVATE'), 'Handles DEACTIVATE operation');
    assert.ok(content.includes('getSupportedOperations()'), 'Validates supported operations against domain metadata');
});

test('AC-11: Canonical Owner Delegation Architecture (No duplicate source of truth)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/admin/service/impl/SupportAdminConfigurationServiceImpl.java');
    const content = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(content.includes('slaPolicyService.activatePolicy'), 'Delegates SLA activation to SlaPolicyService');
    assert.ok(content.includes('businessScheduleService.activateSchedule'), 'Delegates schedule activation to BusinessScheduleService');
    assert.ok(content.includes('escalationPolicyService.activatePolicy'), 'Delegates escalation policy activation to EscalationPolicyService');
});

test('AC-12: Centralized Administrative Change History & Audit Logs', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/admin/service/impl/SupportAdminConfigurationServiceImpl.java');
    const content = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(content.includes('recordAudit('), 'recordAudit records changes');
    assert.ok(content.includes('diffSummary'), 'diffSummary captures changes');
    assert.ok(content.includes('getAuditLogs('), 'getAuditLogs supports query');
});

test('AC-13: Multi-Tenant Isolation & Company Scope Enforcement', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/admin/service/impl/SupportAdminConfigurationServiceImpl.java');
    const content = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(content.includes('enforceTenantScope'), 'enforceTenantScope enforces multi-tenant boundaries');
    assert.ok(content.includes('isCompanyScopeAllowed'), 'isCompanyScopeAllowed checks resource vs caller company scope');
});

test('AC-14: Support Agent Dashboard Frontend Administration Navigation Tab', () => {
    const htmlPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.html');
    const content = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(content.includes('id="tab-nav-admin"'), 'Administration tab button required');
    assert.ok(content.includes('data-tab-target="section-admin"'), 'Target must be section-admin');
    assert.ok(content.includes('id="section-admin"'), 'Administration section container required');
});

test('AC-15: Support Agent Dashboard Frontend Administration Overview & Metrics', () => {
    const htmlPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.html');
    const content = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(content.includes('id="admin-overview-card"'), 'admin-overview-card container required');
    assert.ok(content.includes('id="badge-admin-system-status"'), 'badge-admin-system-status required');
    assert.ok(content.includes('id="metric-admin-total-domains"'), 'metric-admin-total-domains required');
    assert.ok(content.includes('id="metric-admin-total-records"'), 'metric-admin-total-records required');
    assert.ok(content.includes('id="metric-admin-audit-count"'), 'metric-admin-audit-count required');
    assert.ok(content.includes('id="metric-admin-governance-mode"'), 'metric-admin-governance-mode required');
    assert.ok(content.includes('id="btn-refresh-admin"'), 'btn-refresh-admin required');
});

test('AC-16: Support Agent Dashboard Frontend Domain Cards & Operations', () => {
    const htmlPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.html');
    const jsPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.js');
    const html = fs.readFileSync(htmlPath, 'utf8');
    const js = fs.readFileSync(jsPath, 'utf8');

    assert.ok(html.includes('id="container-admin-domains-list"'), 'container-admin-domains-list required');
    assert.ok(js.includes('loadSupportAdminDomains()'), 'loadSupportAdminDomains function required');
    assert.ok(js.includes('btn-domain-op'), 'btn-domain-op buttons rendered for domain lifecycle operations');
    assert.ok(js.includes('isQualityAuditor()'), 'Checks isQualityAuditor to disable mutating buttons');
});

test('AC-17: Support Agent Dashboard Frontend Pre-Validation Workspace', () => {
    const htmlPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.html');
    const jsPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.js');
    const html = fs.readFileSync(htmlPath, 'utf8');
    const js = fs.readFileSync(jsPath, 'utf8');

    assert.ok(html.includes('id="select-validate-domain"'), 'select-validate-domain required');
    assert.ok(html.includes('id="input-validate-code"'), 'input-validate-code required');
    assert.ok(html.includes('id="btn-run-validation"'), 'btn-run-validation required');
    assert.ok(html.includes('id="container-validation-result"'), 'container-validation-result required');
    assert.ok(js.includes('validateSupportConfig'), 'Wires validateSupportConfig on click');
});

test('AC-18: Support Agent Dashboard Frontend Administrative Audit Log Trail', () => {
    const htmlPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.html');
    const jsPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.js');
    const html = fs.readFileSync(htmlPath, 'utf8');
    const js = fs.readFileSync(jsPath, 'utf8');

    assert.ok(html.includes('id="container-admin-audit-logs"'), 'container-admin-audit-logs required');
    assert.ok(html.includes('id="badge-admin-audit-count"'), 'badge-admin-audit-count required');
    assert.ok(js.includes('loadSupportAdminAudit()'), 'loadSupportAdminAudit function required');
});

test('AC-19: Support Agent Dashboard API Client Endpoints', () => {
    const apiPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.api.js');
    const content = fs.readFileSync(apiPath, 'utf8');

    assert.ok(content.includes('getSupportAdminOverview()'), 'getSupportAdminOverview required');
    assert.ok(content.includes('getSupportAdminDomains()'), 'getSupportAdminDomains required');
    assert.ok(content.includes('getSupportAdminDomain('), 'getSupportAdminDomain required');
    assert.ok(content.includes('validateSupportConfig('), 'validateSupportConfig required');
    assert.ok(content.includes('executeSupportAdminOperation('), 'executeSupportAdminOperation required');
    assert.ok(content.includes('getSupportAdminAudit('), 'getSupportAdminAudit required');
});

test('AC-20: Scope Boundary & Phase 11 Guard (Ensures Modules 52-55 are not prematurely implemented)', () => {
    // Module 52 is Support Team, Department & Specialist Queue Management (Phase 11 second module)
    // Module 53 is Support Manager Workspace
    // Ensure Phase 12+ or subsequent unstarted module packages are not prematurely built
    const prematurePackage = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/workloadbalancing');
    assert.ok(!fs.existsSync(prematurePackage), 'Module 54 (Workload Balancing) must not be prematurely implemented');
});
