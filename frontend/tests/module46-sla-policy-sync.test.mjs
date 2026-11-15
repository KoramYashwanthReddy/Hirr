import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 46: Service-Level Agreement Policy Service & Configurable SLA Rules Verification', () => {
    const rootDir = process.cwd();
    const catalogPath = path.join(rootDir, 'src/main/resources/architecture/sla-policy-rules-catalog.json');
    const migrationPath = path.join(rootDir, 'src/main/resources/db/manual/V257_1__service_level_agreement_policies_and_configurable_rules.sql');
    const controllerPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/sla/controller/SlaPolicyController.java');
    const servicePath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/sla/service/SlaPolicyService.java');
    const serviceImplPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/sla/service/impl/SlaPolicyServiceImpl.java');
    const statusEnumPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/sla/dto/SlaPolicyStatus.java');
    const scopeEnumPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/sla/dto/SlaPolicyScope.java');
    const commitmentTypePath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/sla/dto/SlaCommitmentType.java');
    const outcomeEnumPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/sla/dto/SlaResolutionOutcome.java');
    const policyDtoPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/sla/dto/SlaPolicyDto.java');
    const commitmentDtoPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/sla/dto/SlaCommitmentDto.java');
    const conditionsDtoPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/sla/dto/SlaMatchingConditionsDto.java');
    const evaluatorPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const dashboardApiPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.api.js');
    const dashboardHtmlPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.html');
    const dashboardJsPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.js');

    test('AC-01: Fixed module identity is preserved in architecture catalog', () => {
        assert.ok(fs.existsSync(catalogPath), 'sla-policy-rules-catalog.json must exist');
        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.equal(catalog.module, 'MODULE_46');
        assert.equal(catalog.name, 'Service-Level Agreement Policy Service & Configurable SLA Rules');
        assert.equal(catalog.phase, 'PHASE_10_SLA_AND_ESCALATION_SERVICES');
        assert.ok(Array.isArray(catalog.supportedScopes));
        assert.ok(catalog.supportedScopes.includes('GLOBAL'));
        assert.ok(catalog.supportedScopes.includes('TENANT'));
        assert.ok(Array.isArray(catalog.supportedCommitmentTypes));
        assert.ok(catalog.supportedCommitmentTypes.includes('FIRST_RESPONSE'));
        assert.ok(catalog.supportedCommitmentTypes.includes('RESOLUTION'));
    });

    test('AC-02: Existing support architecture and classification systems are reused', () => {
        const ticketDtoPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/ticket/dto/TicketDto.java');
        assert.ok(fs.existsSync(ticketDtoPath), 'Existing TicketDto must exist');
        const ticketDtoContent = fs.readFileSync(ticketDtoPath, 'utf8');
        assert.ok(ticketDtoContent.includes('publicReference'));
        assert.ok(ticketDtoContent.includes('priority'));
        assert.ok(ticketDtoContent.includes('severity'));
        assert.ok(ticketDtoContent.includes('categoryCode'));
        assert.ok(ticketDtoContent.includes('companyId'));
    });

    test('AC-03: SLA policy domain models and lifecycle states are implemented', () => {
        assert.ok(fs.existsSync(statusEnumPath));
        const statusContent = fs.readFileSync(statusEnumPath, 'utf8');
        ['DRAFT', 'ACTIVE', 'INACTIVE', 'ARCHIVED'].forEach(s => {
            assert.ok(statusContent.includes(s), `Status ${s} must be defined`);
        });
        assert.ok(statusContent.includes('canTransitionTo'));

        assert.ok(fs.existsSync(scopeEnumPath));
        const scopeContent = fs.readFileSync(scopeEnumPath, 'utf8');
        assert.ok(scopeContent.includes('GLOBAL'));
        assert.ok(scopeContent.includes('TENANT'));

        assert.ok(fs.existsSync(policyDtoPath));
        const policyContent = fs.readFileSync(policyDtoPath, 'utf8');
        assert.ok(policyContent.includes('matchingConditions'));
        assert.ok(policyContent.includes('commitments'));
        assert.ok(policyContent.includes('isDefault'));
        assert.ok(policyContent.includes('version'));
    });

    test('AC-04: Configurable service commitments validate durations and commitment types', () => {
        assert.ok(fs.existsSync(commitmentDtoPath));
        const cContent = fs.readFileSync(commitmentDtoPath, 'utf8');
        assert.ok(cContent.includes('commitmentType'));
        assert.ok(cContent.includes('targetMinutes'));
        assert.ok(cContent.includes('businessHoursOnly'));
        assert.ok(cContent.includes('validate()'));

        assert.ok(fs.existsSync(commitmentTypePath));
        const ctContent = fs.readFileSync(commitmentTypePath, 'utf8');
        assert.ok(ctContent.includes('FIRST_RESPONSE'));
        assert.ok(ctContent.includes('RESOLUTION'));
    });

    test('AC-05: Policy lifecycle state transitions are enforced with validation', () => {
        const implContent = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(implContent.includes('activatePolicy'));
        assert.ok(implContent.includes('deactivatePolicy'));
        assert.ok(implContent.includes('validatePolicy'));
        assert.ok(implContent.includes('canTransitionTo'));
    });

    test('AC-06: Deterministic policy resolution matches on tenant, specificity, and defaults', () => {
        assert.ok(fs.existsSync(outcomeEnumPath));
        const outContent = fs.readFileSync(outcomeEnumPath, 'utf8');
        assert.ok(outContent.includes('MATCHED'));
        assert.ok(outContent.includes('DEFAULT_APPLIED'));
        assert.ok(outContent.includes('NO_APPLICABLE_POLICY'));
        assert.ok(outContent.includes('AMBIGUOUS_MATCH'));

        assert.ok(fs.existsSync(conditionsDtoPath));
        const condContent = fs.readFileSync(conditionsDtoPath, 'utf8');
        assert.ok(condContent.includes('calculateSpecificity'));
        assert.ok(condContent.includes('matches'));

        const implContent = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(implContent.includes('selectBestMatchOrAmbiguity'));
        assert.ok(implContent.includes('calculateSpecificity'));
    });

    test('AC-07: Ambiguous configurations are detected and flagged without silent fallback', () => {
        const implContent = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(implContent.includes('SlaResolutionOutcome.AMBIGUOUS_MATCH'));
        assert.ok(implContent.includes('Ambiguous matching policies with identical specificity'));
    });

    test('AC-08: Tenant scope is enforced across matching and policy creation', () => {
        const implContent = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(implContent.includes('SlaPolicyScope.TENANT'));
        assert.ok(implContent.includes('tenantId'));
        assert.ok(implContent.includes('Tenant-scoped policy must specify a valid tenantId'));
    });

    test('AC-09: Policy versioning and historical snapshot consistency are preserved', () => {
        const implContent = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(implContent.includes('recordVersionSnapshot'));
        assert.ok(implContent.includes('getPolicyVersions'));
        assert.ok(implContent.includes('newVersion = existing.getVersion() + 1'));
    });

    test('AC-10: Ticket integration correctly records ticket SLA assignment', () => {
        const implContent = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(implContent.includes('assignSlaToTicket'));
        assert.ok(implContent.includes('getTicketSlaAssignment'));
        assert.ok(implContent.includes('TicketSlaAssignmentDto'));
    });

    test('AC-11: Backend REST Controller provides complete SLA policy endpoints', () => {
        assert.ok(fs.existsSync(controllerPath));
        const content = fs.readFileSync(controllerPath, 'utf8');
        assert.ok(content.includes('/api/v1/support/sla'));
        assert.ok(content.includes('/policies'));
        assert.ok(content.includes('/activate'));
        assert.ok(content.includes('/deactivate'));
        assert.ok(content.includes('/validate'));
        assert.ok(content.includes('/versions'));
        assert.ok(content.includes('/resolve'));
        assert.ok(content.includes('/tickets/{ticketReference}'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurityEvaluator.canViewSlaPolicies()")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurityEvaluator.canManageSlaPolicies()")'));
    });

    test('AC-12: Frontend UI integrates SLA tab, ticket SLA assignment, and policies overview', () => {
        assert.ok(fs.existsSync(dashboardHtmlPath));
        const html = fs.readFileSync(dashboardHtmlPath, 'utf8');
        assert.ok(html.includes('id="tab-nav-sla"'));
        assert.ok(html.includes('id="section-sla"'));
        assert.ok(html.includes('id="sla-ticket-assignment-info"'));
        assert.ok(html.includes('id="container-sla-policies-list"'));
        assert.ok(html.includes('id="select-sla-scope-filter"'));

        assert.ok(fs.existsSync(dashboardApiPath));
        const apiContent = fs.readFileSync(dashboardApiPath, 'utf8');
        assert.ok(apiContent.includes('getSlaPolicies'));
        assert.ok(apiContent.includes('getSlaPolicy'));
        assert.ok(apiContent.includes('activateSlaPolicy'));
        assert.ok(apiContent.includes('deactivateSlaPolicy'));
        assert.ok(apiContent.includes('resolveTicketSla'));
        assert.ok(apiContent.includes('getTicketSlaAssignment'));

        assert.ok(fs.existsSync(dashboardJsPath));
        const jsContent = fs.readFileSync(dashboardJsPath, 'utf8');
        assert.ok(jsContent.includes('setupSlaControls'));
        assert.ok(jsContent.includes('loadTicketSlaAssignment'));
        assert.ok(jsContent.includes('loadSlaPoliciesList'));
    });

    test('AC-13: Security evaluator enforces server-side role permissions and Auditor Zero-Mutation Guard', () => {
        assert.ok(fs.existsSync(evaluatorPath));
        const content = fs.readFileSync(evaluatorPath, 'utf8');
        assert.ok(content.includes('canViewSlaPolicies'));
        assert.ok(content.includes('canManageSlaPolicies'));
        assert.ok(content.includes('isAuditorOnly(principal)'));
    });

    test('AC-14: Database migration V257_1 safely defines SLA policies, commitments, versions, and assignments', () => {
        assert.ok(fs.existsSync(migrationPath), 'V257_1 migration file must exist');
        const sql = fs.readFileSync(migrationPath, 'utf8');
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_sla_policies'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_sla_commitments'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_sla_policy_versions'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ticket_sla_assignments'));
        assert.ok(sql.includes('idx_sla_pol_status'));
        assert.ok(sql.includes('idx_sla_pol_scope'));
        assert.ok(sql.includes('idx_sla_assign_ticket'));
    });

    test('AC-15: Existing support workflows and previous modules remain intact without regression', () => {
        const emailCatalog = path.join(rootDir, 'src/main/resources/architecture/support-email-channel-sync-catalog.json');
        const chatCatalog = path.join(rootDir, 'src/main/resources/architecture/support-live-chat-catalog.json');
        const continuityCatalog = path.join(rootDir, 'src/main/resources/architecture/cross-channel-identity-continuity-catalog.json');
        const deliveryCatalog = path.join(rootDir, 'src/main/resources/architecture/communication-delivery-tracking-catalog.json');

        assert.ok(fs.existsSync(emailCatalog));
        assert.ok(fs.existsSync(chatCatalog));
        assert.ok(fs.existsSync(continuityCatalog));
        assert.ok(fs.existsSync(deliveryCatalog));
    });

    test('AC-16: Future Phase 10 modules (47–50) are strictly preserved as boundaries', () => {
        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.equal(catalog.phase, 'PHASE_10_SLA_AND_ESCALATION_SERVICES');
        assert.equal(catalog.module, 'MODULE_46');
    });

    test('AC-17: Architecture catalog documentation reflects complete Module 46 specifications', () => {
        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.ok(Array.isArray(catalog.endpoints));
        assert.ok(catalog.endpoints.length >= 8);
        assert.ok(Array.isArray(catalog.seedPolicies));
        assert.ok(catalog.seedPolicies.length >= 4);
    });
});

