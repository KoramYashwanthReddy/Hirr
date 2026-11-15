import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified monitoring domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/service-health-monitoring-metrics-alerting-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_107_SERVICE_HEALTH_MONITORING_METRICS_ALERTING_OPERATIONAL_DASHBOARDS');
    assert.equal(catalog.phase, 'PHASE_22_RELIABILITY_OBSERVABILITY_PERFORMANCE');

    // 7 domains
    const domainIds = catalog.domains.map(d => d.id || d.domainKey);
    assert.ok(domainIds.includes('SERVICE_HEALTH_REGISTRY'), 'Must include SERVICE_HEALTH_REGISTRY');
    assert.ok(domainIds.includes('HEALTH_CHECK_FRAMEWORK'), 'Must include HEALTH_CHECK_FRAMEWORK');
    assert.ok(domainIds.includes('METRICS_COLLECTION'), 'Must include METRICS_COLLECTION');
    assert.ok(domainIds.includes('ALERT_RULE_MANAGEMENT'), 'Must include ALERT_RULE_MANAGEMENT');
    assert.ok(domainIds.includes('ALERT_LIFECYCLE_ENGINE'), 'Must include ALERT_LIFECYCLE_ENGINE');
    assert.ok(domainIds.includes('ALERT_NOTIFICATION_DISPATCH'), 'Must include ALERT_NOTIFICATION_DISPATCH');
    assert.ok(domainIds.includes('OPERATIONAL_DASHBOARDS'), 'Must include OPERATIONAL_DASHBOARDS');

    // 8 Invariants INV-MON-01 to INV-MON-08
    const invariantIds = catalog.invariants.map(i => i.id);
    assert.ok(invariantIds.includes('INV-MON-01'), 'Must include INV-MON-01');
    assert.ok(invariantIds.includes('INV-MON-02'), 'Must include INV-MON-02');
    assert.ok(invariantIds.includes('INV-MON-03'), 'Must include INV-MON-03');
    assert.ok(invariantIds.includes('INV-MON-04'), 'Must include INV-MON-04');
    assert.ok(invariantIds.includes('INV-MON-05'), 'Must include INV-MON-05');
    assert.ok(invariantIds.includes('INV-MON-06'), 'Must include INV-MON-06');
    assert.ok(invariantIds.includes('INV-MON-07'), 'Must include INV-MON-07');
    assert.ok(invariantIds.includes('INV-MON-08'), 'Must include INV-MON-08');

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module107-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('INV-MON-01'), 'Implementation map must document INV-MON-01');
    assert.ok(mapContent.includes('INV-MON-03'), 'Implementation map must document INV-MON-03');
});

test('AC-06 to AC-10: Database Migration V295_21 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_21__service_health_monitoring_metrics_alerting.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_21 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_monitored_services'), 'Must create support_monitored_services table');
    assert.ok(sql.includes('support_alert_rules'), 'Must create support_alert_rules table');
    assert.ok(sql.includes('support_alert_occurrences'), 'Must create support_alert_occurrences table');
    assert.ok(sql.includes('support_alert_lifecycle_events'), 'Must create support_alert_lifecycle_events table');
    assert.ok(sql.includes('idx_alert_fingerprint'), 'Must create fingerprint index');

    // Entities
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/entity/SupportMonitoredServiceEntity.java')), 'SupportMonitoredServiceEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/entity/SupportAlertRuleEntity.java')), 'SupportAlertRuleEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/entity/SupportAlertOccurrenceEntity.java')), 'SupportAlertOccurrenceEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/entity/SupportAlertLifecycleEventEntity.java')), 'SupportAlertLifecycleEventEntity must exist');

    // Repositories
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/repository/SupportMonitoredServiceRepository.java')), 'SupportMonitoredServiceRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/repository/SupportAlertRuleRepository.java')), 'SupportAlertRuleRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/repository/SupportAlertOccurrenceRepository.java')), 'SupportAlertOccurrenceRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/repository/SupportAlertLifecycleEventRepository.java')), 'SupportAlertLifecycleEventRepository must exist');
});

test('AC-11 to AC-15: Service Health Monitoring Service & Bounded Timeout Probing (INV-MON-01, INV-MON-02)', () => {
    const serviceImplPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/service/impl/SupportServiceHealthMonitoringServiceImpl.java');
    assert.ok(fs.existsSync(serviceImplPath), 'SupportServiceHealthMonitoringServiceImpl must exist');

    const content = fs.readFileSync(serviceImplPath, 'utf8');
    assert.ok(content.includes('PROBE_TIMEOUT_SECONDS = 2'), 'Must enforce bounded timeout <= 2000ms');
    assert.ok(content.includes('findDeadlockedThreads'), 'Must probe JVM deadlock for liveness');
    assert.ok(content.includes('readinessStatus'), 'Must track readiness separately from liveness');
    assert.ok(content.includes('livenessStatus'), 'Must track liveness decoupled from downstream dependencies');
    assert.ok(content.includes('getDashboardSummary'), 'Must calculate dashboard KPI metrics');
});

test('AC-16 to AC-20: Alert Management & Deduplication Engine (INV-MON-03, INV-MON-04)', () => {
    const alertServicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/service/impl/SupportAlertManagementServiceImpl.java');
    assert.ok(fs.existsSync(alertServicePath), 'SupportAlertManagementServiceImpl must exist');

    const content = fs.readFileSync(alertServicePath, 'utf8');
    assert.ok(content.includes('computeFingerprint'), 'Must implement deterministic fingerprinting');
    assert.ok(content.includes('SHA-256'), 'Must use SHA-256 for deterministic alert fingerprinting');
    assert.ok(content.includes('occurrence.setOccurrenceCount(occurrence.getOccurrenceCount() + 1)'), 'Must increment count on repeated firing');
    assert.ok(content.includes('acknowledgeAlert'), 'Must support alert acknowledgement');
    assert.ok(content.includes('resolveAlert'), 'Must support alert resolution');
    assert.ok(content.includes('suppressAlert'), 'Must support alert suppression');
});

test('AC-21 to AC-25: Automated Recovery & Idempotent Notification Dispatch (INV-MON-05, INV-MON-08)', () => {
    const alertServicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/service/impl/SupportAlertManagementServiceImpl.java');
    const content = fs.readFileSync(alertServicePath, 'utf8');

    assert.ok(content.includes('AUTO_RESOLVED'), 'Must record AUTO_RESOLVED lifecycle event on metric normalization');
    assert.ok(content.includes('SYSTEM_AUTO_RECOVERY'), 'Must record actor as SYSTEM_AUTO_RECOVERY');
    assert.ok(content.includes('idempotencyKey'), 'Must construct idempotencyKey for notification dispatch');
    assert.ok(content.includes('ALERT:'), 'Idempotency key must follow ALERT: pattern');
    assert.ok(content.includes('dispatchNotificationSafely'), 'Notification dispatch must be failure-isolated');
});

test('AC-26 to AC-30: REST Controller & Security Evaluator with Auditor Zero-Mutation Guard (INV-MON-07)', () => {
    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/observability/controller/SupportHealthMonitoringController.java');
    assert.ok(fs.existsSync(controllerPath), 'SupportHealthMonitoringController must exist');

    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('/api/v1/support/health-monitoring'), 'Controller must map to /api/v1/support/health-monitoring');
    assert.ok(controllerContent.includes('/dashboard/summary'), 'Controller must expose summary endpoint');
    assert.ok(controllerContent.includes('/services/probe'), 'Controller must expose probe endpoint');
    assert.ok(controllerContent.includes('/alerts/{alertId}/acknowledge'), 'Controller must expose acknowledge endpoint');
    assert.ok(controllerContent.includes('/alerts/{alertId}/resolve'), 'Controller must expose resolve endpoint');

    // Security Evaluator
    const evalPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evalContent = fs.readFileSync(evalPath, 'utf8');
    assert.ok(evalContent.includes('canViewHealthDashboard'), 'Evaluator must implement canViewHealthDashboard');
    assert.ok(evalContent.includes('canManageAlerts'), 'Evaluator must implement canManageAlerts');
    assert.ok(evalContent.includes('canManageAlertRules'), 'Evaluator must implement canManageAlertRules');
    assert.ok(evalContent.includes('Auditor Zero-Mutation Guard'), 'Evaluator must enforce Auditor Zero-Mutation Guard');
});

test('AC-31 to AC-35: Frontend Operational Dashboard & SRE Console', () => {
    const htmlPath = path.join(projectRoot, 'frontend/app/support-health-monitoring/index.html');
    assert.ok(fs.existsSync(htmlPath), 'index.html must exist');

    const htmlContent = fs.readFileSync(htmlPath, 'utf8');
    assert.ok(htmlContent.includes('Service Health Monitoring &amp; Alerting'), 'HTML must have title');
    assert.ok(htmlContent.includes('tab-services'), 'HTML must have services tab');
    assert.ok(htmlContent.includes('tab-alerts'), 'HTML must have alerts tab');
    assert.ok(htmlContent.includes('tab-rules'), 'HTML must have rules tab');
    assert.ok(htmlContent.includes('tab-catalog'), 'HTML must have catalog tab');

    const cssPath = path.join(projectRoot, 'frontend/app/support-health-monitoring/health-monitoring.css');
    assert.ok(fs.existsSync(cssPath), 'CSS file must exist');

    const jsPath = path.join(projectRoot, 'frontend/app/support-health-monitoring/health-monitoring.js');
    assert.ok(fs.existsSync(jsPath), 'JS file must exist');

    const apiPath = path.join(projectRoot, 'frontend/app/support-health-monitoring/health-monitoring.api.js');
    assert.ok(fs.existsSync(apiPath), 'API client file must exist');
});

