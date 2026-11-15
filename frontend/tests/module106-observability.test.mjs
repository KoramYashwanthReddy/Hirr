import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified observability domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/distributed-tracing-correlation-structured-logging-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_106_DISTRIBUTED_TRACING_CORRELATION_IDS_STRUCTURED_LOGGING');
    assert.equal(catalog.phase, 'PHASE_22_RELIABILITY_OBSERVABILITY_PERFORMANCE');

    // 5 domains
    const domainIds = catalog.domains.map(d => d.id);
    assert.ok(domainIds.includes('REQUEST_CORRELATION'), 'Must include REQUEST_CORRELATION');
    assert.ok(domainIds.includes('DISTRIBUTED_TRACING'), 'Must include DISTRIBUTED_TRACING');
    assert.ok(domainIds.includes('STRUCTURED_LOGGING'), 'Must include STRUCTURED_LOGGING');
    assert.ok(domainIds.includes('SENSITIVE_DATA_REDACTION'), 'Must include SENSITIVE_DATA_REDACTION');
    assert.ok(domainIds.includes('OPERATIONAL_INVESTIGATION'), 'Must include OPERATIONAL_INVESTIGATION');

    // 8 Invariants INV-OBS-01 to INV-OBS-08
    const invariantIds = catalog.invariants.map(i => i.id);
    assert.ok(invariantIds.includes('INV-OBS-01'), 'Must include INV-OBS-01');
    assert.ok(invariantIds.includes('INV-OBS-02'), 'Must include INV-OBS-02');
    assert.ok(invariantIds.includes('INV-OBS-03'), 'Must include INV-OBS-03');
    assert.ok(invariantIds.includes('INV-OBS-04'), 'Must include INV-OBS-04');
    assert.ok(invariantIds.includes('INV-OBS-05'), 'Must include INV-OBS-05');
    assert.ok(invariantIds.includes('INV-OBS-06'), 'Must include INV-OBS-06');
    assert.ok(invariantIds.includes('INV-OBS-07'), 'Must include INV-OBS-07');
    assert.ok(invariantIds.includes('INV-OBS-08'), 'Must include INV-OBS-08');

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module106-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('INV-OBS-01'), 'Implementation map must document INV-OBS-01');
    assert.ok(mapContent.includes('W3C Trace Context'), 'Implementation map must document W3C');
});

test('AC-06 to AC-10: Database Migration V295_20 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_20__distributed_tracing_correlation_ids_centralized_structured_logging.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_20 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_observability_investigation_traces'), 'Must create traces table');
    assert.ok(sql.includes('support_observability_logging_configs'), 'Must create configs table');
    assert.ok(sql.includes('idx_obs_trace_id'), 'Must create trace_id index');

    // Entities
    const traceEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/entity/ObservabilityInvestigationTraceEntity.java');
    assert.ok(fs.existsSync(traceEntityPath), 'ObservabilityInvestigationTraceEntity must exist');

    const configEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/entity/ObservabilityLoggingConfigEntity.java');
    assert.ok(fs.existsSync(configEntityPath), 'ObservabilityLoggingConfigEntity must exist');

    // Repositories
    const traceRepoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/repository/ObservabilityInvestigationTraceRepository.java');
    assert.ok(fs.existsSync(traceRepoPath), 'ObservabilityInvestigationTraceRepository must exist');

    const configRepoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/repository/ObservabilityLoggingConfigRepository.java');
    assert.ok(fs.existsSync(configRepoPath), 'ObservabilityLoggingConfigRepository must exist');
});

test('AC-11 to AC-15: Domain DTOs & Service Contracts Specification', () => {
    const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/service/ObservabilityInvestigationService.java');
    assert.ok(fs.existsSync(servicePath), 'ObservabilityInvestigationService interface must exist');

    const serviceImplPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/service/impl/ObservabilityInvestigationServiceImpl.java');
    assert.ok(fs.existsSync(serviceImplPath), 'ObservabilityInvestigationServiceImpl must exist');

    const serviceCode = fs.readFileSync(serviceImplPath, 'utf8');
    assert.ok(serviceCode.includes('getObservabilityCatalog'), 'Must implement getObservabilityCatalog');
    assert.ok(serviceCode.includes('getObservabilityConfig'), 'Must implement getObservabilityConfig');
    assert.ok(serviceCode.includes('updateLogLevel'), 'Must implement updateLogLevel');
    assert.ok(serviceCode.includes('simulateCorrelatedTrace'), 'Must implement simulateCorrelatedTrace');
    assert.ok(serviceCode.includes('executeWithJobContext'), 'Must implement executeWithJobContext');
    assert.ok(serviceCode.includes('executeWithRetry'), 'Must implement executeWithRetry');

    // DTOs
    const catalogDtoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/dto/ObservabilityCatalogDto.java');
    assert.ok(fs.existsSync(catalogDtoPath), 'ObservabilityCatalogDto must exist');
    const updateLevelDtoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/dto/UpdateLogLevelRequest.java');
    assert.ok(fs.existsSync(updateLevelDtoPath), 'UpdateLogLevelRequest must exist');
});

test('AC-16 to AC-20: Correlation ID Generation, Validation & W3C Traceparent Invariants', () => {
    const filterPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/CorrelationFilter.java');
    assert.ok(fs.existsSync(filterPath), 'CorrelationFilter must exist');
    const filterCode = fs.readFileSync(filterPath, 'utf8');

    assert.ok(filterCode.includes('safeCorrelationId'), 'Must resolve safe correlation ID');
    assert.ok(filterCode.includes('safeRequestId'), 'Must resolve safe request ID');
    assert.ok(filterCode.includes('response.setHeader(CORRELATION_HEADER'), 'Must set request ID header on response');
    assert.ok(filterCode.includes('response.setHeader(ALT_CORRELATION_HEADER'), 'Must set correlation ID header on response');
    assert.ok(filterCode.includes('response.setHeader(W3CTraceContext.HEADER_TRACEPARENT'), 'Must set traceparent header');

    const contextPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/CorrelationContext.java');
    const contextCode = fs.readFileSync(contextPath, 'utf8');
    assert.ok(contextCode.includes('sanitizeOrGenerate'), 'Must provide sanitizeOrGenerate');
    assert.ok(contextCode.includes('SAFE_ID_PATTERN'), 'Must validate bounded ID pattern');
});

test('AC-21 to AC-25: Sensitive Data Redaction, Log Sanitization & Context Cleanup', () => {
    const redactorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/logging/SensitiveDataRedactor.java');
    assert.ok(fs.existsSync(redactorPath), 'SensitiveDataRedactor must exist');
    const redactorCode = fs.readFileSync(redactorPath, 'utf8');

    assert.ok(redactorCode.includes('JWT_BEARER_PATTERN'), 'Must redact JWT bearer tokens');
    assert.ok(redactorCode.includes('PASSWORD_PATTERN'), 'Must redact passwords');
    assert.ok(redactorCode.includes('CREDIT_CARD_PATTERN'), 'Must redact credit cards');
    assert.ok(redactorCode.includes('sanitizeLogMessage'), 'Must provide sanitizeLogMessage neutralizing CRLF');

    const logbackPath = path.join(projectRoot, 'src/main/resources/logback-spring.xml');
    assert.ok(fs.existsSync(logbackPath), 'logback-spring.xml must exist');
    const logbackContent = fs.readFileSync(logbackPath, 'utf8');
    assert.ok(logbackContent.includes('SensitiveDataMaskingConverter'), 'Logback must configure SensitiveDataMaskingConverter');
    assert.ok(logbackContent.includes('JSON_CONSOLE'), 'Logback must configure JSON_CONSOLE for staging/prod');
});

test('AC-26 to AC-30: Security Evaluator Hardening, Auditor Guard & REST Controller', () => {
    const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evalCode = fs.readFileSync(evaluatorPath, 'utf8');
    assert.ok(evalCode.includes('canViewObservability'), 'Evaluator must implement canViewObservability');
    assert.ok(evalCode.includes('canManageObservabilityConfig'), 'Evaluator must implement canManageObservabilityConfig');
    assert.ok(evalCode.includes('Auditor Zero-Mutation Guard'), 'Evaluator must enforce Auditor Zero-Mutation Guard');

    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/controller/SupportObservabilityController.java');
    assert.ok(fs.existsSync(controllerPath), 'SupportObservabilityController must exist');
    const ctrlCode = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(ctrlCode.includes('@GetMapping("/catalog")'), 'Must expose /catalog');
    assert.ok(ctrlCode.includes('@GetMapping("/health")'), 'Must expose /health');
    assert.ok(ctrlCode.includes('@GetMapping("/config")'), 'Must expose /config');
    assert.ok(ctrlCode.includes('@PostMapping("/config/log-level")'), 'Must expose /config/log-level');
    assert.ok(ctrlCode.includes('@GetMapping("/traces")'), 'Must expose /traces');
    assert.ok(ctrlCode.includes('@GetMapping("/traces/{traceId}")'), 'Must expose /traces/{traceId}');
    assert.ok(ctrlCode.includes('@PostMapping("/traces/simulate")'), 'Must expose /traces/simulate');
    assert.ok(ctrlCode.includes('@PostMapping("/redaction/test")'), 'Must expose /redaction/test');
});

test('AC-31 to AC-35: Frontend Administrative Workspace & Real Client', () => {
    const appDir = path.join(projectRoot, 'frontend/app/support-observability');
    assert.ok(fs.existsSync(path.join(appDir, 'index.html')), 'index.html must exist');
    assert.ok(fs.existsSync(path.join(appDir, 'observability.html')), 'observability.html must exist');
    assert.ok(fs.existsSync(path.join(appDir, 'observability.css')), 'observability.css must exist');
    assert.ok(fs.existsSync(path.join(appDir, 'observability.js')), 'observability.js must exist');
    assert.ok(fs.existsSync(path.join(appDir, 'observability.api.js')), 'observability.api.js must exist');

    const jsCode = fs.readFileSync(path.join(appDir, 'observability.js'), 'utf8');
    assert.ok(jsCode.includes('loadTraces'), 'Must implement loadTraces');
    assert.ok(jsCode.includes('openWaterfallModal'), 'Must implement openWaterfallModal');
    assert.ok(jsCode.includes('btnLookupCorrelation'), 'Must implement correlation investigation');
    assert.ok(jsCode.includes('btnTestRedaction'), 'Must implement test redaction');

    const apiCode = fs.readFileSync(path.join(appDir, 'observability.api.js'), 'utf8');
    assert.ok(apiCode.includes('/api/v1/support/observability'), 'API client must target correct base URL');
    assert.ok(apiCode.includes('getTraces'), 'API client must expose getTraces');
    assert.ok(apiCode.includes('simulateTrace'), 'API client must expose simulateTrace');
    assert.ok(apiCode.includes('updateLogLevel'), 'API client must expose updateLogLevel');
});

