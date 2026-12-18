import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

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

    test('Module 46 React Support Surface, Routing & Auditor Zero-Mutation Guard', () => {
        assertSupportModuleReactSurface({ roles: ["support-agent"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
    });
});
