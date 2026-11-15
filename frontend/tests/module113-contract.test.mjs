import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified contract testing domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/api-event-contract-testing-compatibility-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_113_API_EVENT_CONTRACT_TESTING_COMPATIBILITY');
    assert.equal(catalog.phase, 'PHASE_23_DELIVERY_INTEGRATION_MIGRATION');

    // 7 domains
    const domainKeys = catalog.domains.map(d => d.domainKey);
    assert.ok(domainKeys.includes('API_CONTRACT_SPECIFICATION'), 'Must include API_CONTRACT_SPECIFICATION');
    assert.ok(domainKeys.includes('API_PROVIDER_VERIFICATION'), 'Must include API_PROVIDER_VERIFICATION');
    assert.ok(domainKeys.includes('API_CONSUMER_EXPECTATION_TESTING'), 'Must include API_CONSUMER_EXPECTATION_TESTING');
    assert.ok(domainKeys.includes('EVENT_SCHEMA_CONTRACT_GOVERNANCE'), 'Must include EVENT_SCHEMA_CONTRACT_GOVERNANCE');
    assert.ok(domainKeys.includes('BACKWARD_COMPATIBILITY_ANALYSIS'), 'Must include BACKWARD_COMPATIBILITY_ANALYSIS');
    assert.ok(domainKeys.includes('SECURITY_CONTRACT_INTEGRITY'), 'Must include SECURITY_CONTRACT_INTEGRITY');
    assert.ok(domainKeys.includes('SRE_CONTRACT_GOVERNANCE_CONSOLE'), 'Must include SRE_CONTRACT_GOVERNANCE_CONSOLE');

    // 8 Invariants INV-CONTRACT-01 to INV-CONTRACT-08
    const invariantIds = catalog.invariants.map(i => i.id);
    for (let i = 1; i <= 8; i++) {
        assert.ok(invariantIds.includes(`INV-CONTRACT-0${i}`), `Must include INV-CONTRACT-0${i}`);
    }

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module113-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('Modular Monolith'), 'Implementation map must document monolith reality');
    assert.ok(mapContent.includes('INV-CONTRACT-01'), 'Implementation map must document INV-CONTRACT-01');
    assert.ok(mapContent.includes('INV-CONTRACT-02'), 'Implementation map must document INV-CONTRACT-02');
    assert.ok(mapContent.includes('INV-CONTRACT-05'), 'Implementation map must document INV-CONTRACT-05');
    assert.ok(mapContent.includes('INV-CONTRACT-07'), 'Implementation map must document INV-CONTRACT-07');
});

test('AC-06 to AC-10: Database Migration V295_27 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_27__api_event_contract_testing_compatibility.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_27 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_api_contracts'), 'Must create support_api_contracts table');
    assert.ok(sql.includes('support_event_contracts'), 'Must create support_event_contracts table');
    assert.ok(sql.includes('support_contract_verifications'), 'Must create support_contract_verifications table');
    assert.ok(sql.includes('support_contract_baselines'), 'Must create support_contract_baselines table');
    assert.ok(sql.includes('CTR-SUP-TICKETS-V1'), 'Must seed core API contracts');
    assert.ok(sql.includes('EVT-SUP-TICKET-CREATED-V1'), 'Must seed core Event contracts');

    // Verify entity files exist
    const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/contract/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportApiContractEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportEventContractEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportContractVerificationEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportContractBaselineEntity.java')));

    // Verify repository files exist
    const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/contract/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportApiContractRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportEventContractRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportContractVerificationRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportContractBaselineRepository.java')));
});

test('AC-11 to AC-15: API Contract Governance Service & DTOs', () => {
    const serviceInterface = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/contract/service/SupportContractGovernanceService.java');
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/contract/service/impl/SupportContractGovernanceServiceImpl.java');
    assert.ok(fs.existsSync(serviceInterface), 'Service interface must exist');
    assert.ok(fs.existsSync(serviceImpl), 'Service implementation must exist');

    const serviceContent = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(serviceContent.includes('registerApiContract'), 'Service must implement registerApiContract');
    assert.ok(serviceContent.includes('getAllApiContracts'), 'Service must implement getAllApiContracts');
    assert.ok(serviceContent.includes('triggerVerification'), 'Service must implement triggerVerification');
    assert.ok(serviceContent.includes('approveBaseline'), 'Service must implement approveBaseline');
    assert.ok(serviceContent.includes('analyzeCompatibility'), 'Service must implement analyzeCompatibility');

    // Verify DTO files exist
    const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/contract/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'ContractCatalogDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ApiContractDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateApiContractRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ContractVerificationDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ContractDashboardSummaryDto.java')));
});

test('AC-16 to AC-20: Event Schema Contract & Idempotency Governance (INV-CONTRACT-05)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/contract/service/impl/SupportContractGovernanceServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImpl, 'utf8');

    // INV-CONTRACT-05 verification in service
    assert.ok(serviceContent.includes('INV-CONTRACT-05 Violation'), 'Service must enforce idempotency key field on event schemas');
    assert.ok(serviceContent.includes('idempotencyKeyField'), 'Service must check idempotencyKeyField');

    // Check entity has idempotencyKeyField
    const eventEntity = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/contract/entity/SupportEventContractEntity.java');
    const entityContent = fs.readFileSync(eventEntity, 'utf8');
    assert.ok(entityContent.includes('idempotencyKeyField'), 'Event entity must contain idempotencyKeyField');
    assert.ok(entityContent.includes('CLOUDEVENTS_1_0'), 'Event entity must default to CloudEvents standard envelope');

    // Check DTO
    const eventDto = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/contract/dto/EventContractDto.java');
    assert.ok(fs.existsSync(eventDto), 'EventContractDto must exist');
});

test('AC-21 to AC-25: Automated Backward Compatibility Differential Analyzer (INV-CONTRACT-02)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/contract/service/impl/SupportContractGovernanceServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImpl, 'utf8');

    // Four explicit compatibility states
    assert.ok(serviceContent.includes('COMPATIBLE'), 'Analyzer must support COMPATIBLE state');
    assert.ok(serviceContent.includes('BREAKING_CHANGE'), 'Analyzer must support BREAKING_CHANGE state');
    assert.ok(serviceContent.includes('REVIEW_REQUIRED'), 'Analyzer must support REVIEW_REQUIRED state');
    assert.ok(serviceContent.includes('INSUFFICIENT_EVIDENCE'), 'Analyzer must support INSUFFICIENT_EVIDENCE state');

    // Breaking change rules
    assert.ok(serviceContent.includes('REMOVED_FIELD'), 'Analyzer must detect REMOVED_FIELD');
    assert.ok(serviceContent.includes('CHANGED_FIELD_TYPE'), 'Analyzer must detect CHANGED_FIELD_TYPE');
    assert.ok(serviceContent.includes('ADDED_REQUIRED_FIELD'), 'Analyzer must detect ADDED_REQUIRED_FIELD');
    assert.ok(serviceContent.includes('REMOVED_ENUM_VALUE'), 'Analyzer must detect REMOVED_ENUM_VALUE');

    // Hash computation
    assert.ok(serviceContent.includes('computeSha256'), 'Analyzer must compute SHA-256 hashes of schemas');
    assert.ok(serviceContent.includes('isAllowedInCiCd'), 'Analyzer must compute CI/CD permission gate');
});

test('AC-26 to AC-30: Security Evaluator, Controller & Auditor Zero-Mutation Guard (INV-CONTRACT-07)', () => {
    const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evaluatorContent = fs.readFileSync(evaluatorPath, 'utf8');

    // Evaluator methods
    assert.ok(evaluatorContent.includes('canViewContractDashboard'), 'Evaluator must implement canViewContractDashboard');
    assert.ok(evaluatorContent.includes('canManageContracts'), 'Evaluator must implement canManageContracts');
    assert.ok(evaluatorContent.includes('canExecuteContractVerification'), 'Evaluator must implement canExecuteContractVerification');
    assert.ok(evaluatorContent.includes('canApproveContractBaseline'), 'Evaluator must implement canApproveContractBaseline');

    // Auditor Zero-Mutation Guard (INV-CONTRACT-07)
    assert.ok(evaluatorContent.includes('INV-CONTRACT-07: Auditor Zero-Mutation Guard'), 'Evaluator must enforce INV-CONTRACT-07');

    // SecurityConfig URL matcher
    const securityConfigPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const secContent = fs.readFileSync(securityConfigPath, 'utf8');
    assert.ok(secContent.includes('/api/v1/support/contract-governance/**'), 'SecurityConfig must authorize /api/v1/support/contract-governance/**');

    // REST Controller
    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/contract/controller/SupportContractGovernanceController.java');
    assert.ok(fs.existsSync(controllerPath), 'REST controller must exist');
    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('@RequestMapping("/api/v1/support/contract-governance")'), 'Controller must map to /api/v1/support/contract-governance');
    assert.ok(controllerContent.includes('registerApiContract'), 'Controller must have registerApiContract endpoint');
    assert.ok(controllerContent.includes('registerEventContract'), 'Controller must have registerEventContract endpoint');
    assert.ok(controllerContent.includes('triggerVerification'), 'Controller must have triggerVerification endpoint');
    assert.ok(controllerContent.includes('approveBaseline'), 'Controller must have approveBaseline endpoint');
    assert.ok(controllerContent.includes('analyzeCompatibility'), 'Controller must have analyzeCompatibility endpoint');
});

test('AC-31 to AC-35: Frontend SRE Contract Governance Console & CI/CD Integration', () => {
    const frontendDir = path.join(projectRoot, 'frontend/app/support-contracts');
    assert.ok(fs.existsSync(path.join(frontendDir, 'index.html')), 'index.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'contracts.html')), 'contracts.html embed must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'contracts.css')), 'contracts.css must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'contracts.api.js')), 'contracts.api.js must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'contracts.js')), 'contracts.js must exist');

    const indexHtml = fs.readFileSync(path.join(frontendDir, 'index.html'), 'utf8');
    assert.ok(indexHtml.includes('API &amp; Event Contract Testing'), 'index.html must have correct title');
    assert.ok(indexHtml.includes('kpiPassRate'), 'index.html must have kpiPassRate element');
    assert.ok(indexHtml.includes('apiContractsTab'), 'index.html must have apiContractsTab');
    assert.ok(indexHtml.includes('eventContractsTab'), 'index.html must have eventContractsTab');
    assert.ok(indexHtml.includes('verificationsTab'), 'index.html must have verificationsTab');
    assert.ok(indexHtml.includes('baselinesTab'), 'index.html must have baselinesTab');
    assert.ok(indexHtml.includes('diffToolTab'), 'index.html must have diffToolTab');

    const apiJs = fs.readFileSync(path.join(frontendDir, 'contracts.api.js'), 'utf8');
    assert.ok(apiJs.includes('/api/v1/support/contract-governance'), 'contracts.api.js must target correct base url');
    assert.ok(apiJs.includes('analyzeCompatibility'), 'contracts.api.js must export analyzeCompatibility');
});

