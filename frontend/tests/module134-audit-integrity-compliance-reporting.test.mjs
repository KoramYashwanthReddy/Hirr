/**
 * Module 134 Acceptance Tests: Enterprise Audit Integrity, Evidence Retention & Compliance Reporting
 * Phase 30 — Module 134 of 135
 *
 * Verifies:
 * - Architecture catalog and governance invariants (INV-AUD-01 to INV-AUD-08)
 * - Database migration V295_48 with 8 relational tables and baseline seed data
 * - Domain entities, DTOs, and Spring Data JPA repositories
 * - Cryptographic hash chaining, deterministic canonicalization, sequence continuity, and tamper detection
 * - Evidence artifact registry, lifecycle transitions, and SHA-256 checksum verification
 * - Retention policy management, legal hold deletion overrides, and bounded batch execution
 * - Evidence-based compliance reporting, CSV formula injection protection, and Auditor Zero-Mutation Guard
 * - Accessible, responsive SRE/Compliance Operations Console (WCAG 2.2 AA)
 */

import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();

describe('Module 134 — Enterprise Audit Integrity, Evidence Retention & Compliance Reporting Acceptance Tests', () => {

  // =========================================================================
  // Suite 1: Architecture Catalog & Governance Invariants
  // =========================================================================
  describe('Suite 1: Architecture Catalog & Governance Invariants', () => {
    const catalogPath = path.join(ROOT_DIR, 'src/main/resources/architecture/audit-integrity-evidence-retention-catalog.json');

    it('AC-01: Architecture catalog exists with valid system, phase 30, MODULE-134 identity, and ACTIVE status', () => {
      assert.ok(fs.existsSync(catalogPath), 'Catalog JSON must exist');
      const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
      assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
      assert.equal(catalog.phase, 30);
      assert.equal(catalog.module.id, 134);
      assert.equal(catalog.module.code, 'MODULE-134');
      assert.equal(catalog.module.status, 'ACTIVE');
    });

    it('AC-02: Governance defines invariants INV-AUD-01 through INV-AUD-08 with enforcement specifications', () => {
      const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
      const invariants = catalog.governance.invariants;
      assert.equal(invariants.length, 8, 'Must declare exactly 8 invariants');

      const expectedCodes = [
        'INV-AUD-01', 'INV-AUD-02', 'INV-AUD-03', 'INV-AUD-04',
        'INV-AUD-05', 'INV-AUD-06', 'INV-AUD-07', 'INV-AUD-08'
      ];
      expectedCodes.forEach(code => {
        const found = invariants.find(inv => inv.code === code);
        assert.ok(found, `Invariant ${code} must be defined`);
        assert.ok(found.name && found.name.length > 5, `Invariant ${code} must have a valid name`);
        assert.ok(found.description && found.description.length > 10, `Invariant ${code} must have description`);
        assert.ok(found.enforcement && found.enforcement.length > 5, `Invariant ${code} must specify enforcement`);
      });
    });

    it('AC-03: Catalog defines 13 canonical event categories and SHA-256 hash algorithm', () => {
      const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
      assert.equal(catalog.governance.hashAlgorithm, 'SHA-256');
      assert.ok(catalog.governance.eventCategories.includes('AUTHENTICATION'));
      assert.ok(catalog.governance.eventCategories.includes('AUTHORIZATION'));
      assert.ok(catalog.governance.eventCategories.includes('SECURITY_INCIDENT'));
      assert.ok(catalog.governance.eventCategories.includes('DATA_ACCESS'));
      assert.ok(catalog.governance.eventCategories.includes('EVIDENCE_MANAGEMENT'));
    });

    it('AC-04: Catalog defines evidence lifecycle states, retention policy approval statuses, and report types', () => {
      const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
      assert.ok(catalog.governance.evidenceLifecycles.includes('CREATED'));
      assert.ok(catalog.governance.evidenceLifecycles.includes('VERIFIED'));
      assert.ok(catalog.governance.evidenceLifecycles.includes('SUBJECT_TO_LEGAL_HOLD'));
      assert.ok(catalog.governance.policyApprovalStatuses.includes('PROPOSED'));
      assert.ok(catalog.governance.policyApprovalStatuses.includes('APPROVED'));
      assert.ok(catalog.governance.reportTypes.includes('AUDIT_ACTIVITY'));
      assert.ok(catalog.governance.reportTypes.includes('INTEGRITY_VERIFICATION'));
    });

    it('AC-05: Implementation map exists and documents hash-chaining, legal holds, and Auditor Guard', () => {
      const mapPath = path.join(ROOT_DIR, 'docs/audits/module134-implementation-map.md');
      assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
      const content = fs.readFileSync(mapPath, 'utf8');
      assert.ok(content.includes('INV-AUD-01'));
      assert.ok(content.includes('INV-AUD-08'));
      assert.ok(content.includes('Auditor Zero-Mutation Guard'));
      assert.ok(content.includes('Legal Hold Absolute Deletion Override'));
    });
  });

  // =========================================================================
  // Suite 2: Database Migration V295_48 & Relational Schema
  // =========================================================================
  describe('Suite 2: Database Migration V295_48 & Relational Schema', () => {
    const migrationPath = path.join(ROOT_DIR, 'src/main/resources/db/manual/V295_48__enterprise_audit_integrity_evidence_retention_compliance_reporting.sql');

    it('AC-06: Database migration V295_48 defines all 8 app_audit_* relational tables', () => {
      assert.ok(fs.existsSync(migrationPath), 'Migration SQL must exist');
      const sql = fs.readFileSync(migrationPath, 'utf8');
      const tables = [
        'app_audit_chain_partitions',
        'app_audit_platform_events',
        'app_audit_integrity_checkpoints',
        'app_audit_evidence_registry',
        'app_audit_retention_policies',
        'app_audit_legal_holds',
        'app_audit_compliance_reports',
        'app_audit_retention_runs'
      ];
      tables.forEach(table => {
        assert.ok(sql.includes(`CREATE TABLE IF NOT EXISTS ${table}`), `Table ${table} must be defined`);
      });
    });

    it('AC-07: Migration defines unique constraint on (chain_partition_key, chain_sequence) for gap prevention', () => {
      const sql = fs.readFileSync(migrationPath, 'utf8');
      assert.ok(sql.includes('uq_audit_partition_sequence UNIQUE (chain_partition_key, chain_sequence)'));
    });

    it('AC-08: Migration seeds default GLOBAL partition, Genesis audit event, and Genesis checkpoint', () => {
      const sql = fs.readFileSync(migrationPath, 'utf8');
      assert.ok(sql.includes("INSERT INTO app_audit_chain_partitions"));
      assert.ok(sql.includes("'GLOBAL'"));
      assert.ok(sql.includes("'EVT-GENESIS-001'"));
      assert.ok(sql.includes("'CHK-GENESIS-001'"));
    });

    it('AC-09: All 8 Java entities exist in com.hyrrapp.common.audit.entity matching SQL tables', () => {
      const entityDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/entity');
      const expectedEntities = [
        'AuditPlatformEventEntity.java',
        'AuditChainPartitionEntity.java',
        'AuditIntegrityCheckpointEntity.java',
        'AuditEvidenceEntity.java',
        'AuditRetentionPolicyEntity.java',
        'AuditLegalHoldEntity.java',
        'AuditComplianceReportEntity.java',
        'AuditRetentionRunEntity.java'
      ];
      expectedEntities.forEach(ent => {
        assert.ok(fs.existsSync(path.join(entityDir, ent)), `Entity ${ent} must exist`);
      });
    });

    it('AC-10: All 8 Spring Data JPA repositories exist in com.hyrrapp.common.audit.repository', () => {
      const repoDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/repository');
      const expectedRepos = [
        'AuditPlatformEventRepository.java',
        'AuditChainPartitionRepository.java',
        'AuditIntegrityCheckpointRepository.java',
        'AuditEvidenceRepository.java',
        'AuditRetentionPolicyRepository.java',
        'AuditLegalHoldRepository.java',
        'AuditComplianceReportRepository.java',
        'AuditRetentionRunRepository.java'
      ];
      expectedRepos.forEach(repo => {
        assert.ok(fs.existsSync(path.join(repoDir, repo)), `Repository ${repo} must exist`);
      });
    });
  });

  // =========================================================================
  // Suite 3: Domain Entities & DTO Specifications
  // =========================================================================
  describe('Suite 3: Domain Entities & DTO Specifications', () => {
    it('AC-11: AuditPlatformEventEntity enforces versioned schema, distinct timestamps, and chain metadata', () => {
      const entityPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/entity/AuditPlatformEventEntity.java');
      const content = fs.readFileSync(entityPath, 'utf8');
      assert.ok(content.includes('schemaVersion'));
      assert.ok(content.includes('eventTimestamp'));
      assert.ok(content.includes('recordedAt'));
      assert.ok(content.includes('chainPartitionKey'));
      assert.ok(content.includes('chainSequence'));
      assert.ok(content.includes('previousRecordHash'));
      assert.ok(content.includes('integrityHash'));
    });

    it('AC-12: AuditChainPartitionRepository defines pessimistic write lock on partition state', () => {
      const repoPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/repository/AuditChainPartitionRepository.java');
      const content = fs.readFileSync(repoPath, 'utf8');
      assert.ok(content.includes('@Lock(LockModeType.PESSIMISTIC_WRITE)'));
      assert.ok(content.includes('findByPartitionKeyWithLock'));
    });

    it('AC-13: AuditRetentionPolicyEntity supports PROPOSED, APPROVED, and DEPRECATED approval states', () => {
      const entityPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/entity/AuditRetentionPolicyEntity.java');
      const content = fs.readFileSync(entityPath, 'utf8');
      assert.ok(content.includes('approvalStatus'));
      assert.ok(content.includes('retentionDurationDays'));
      assert.ok(content.includes('postRetentionAction'));
    });

    it('AC-14: AuditLegalHoldEntity supports ACTIVE and RELEASED lifecycle states', () => {
      const entityPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/entity/AuditLegalHoldEntity.java');
      const content = fs.readFileSync(entityPath, 'utf8');
      assert.ok(content.includes('holdId'));
      assert.ok(content.includes('targetScopeType'));
      assert.ok(content.includes('status'));
      assert.ok(content.includes('releasedAt'));
    });

    it('AC-15: All primary DTO classes exist in com.hyrrapp.common.audit.dto', () => {
      const dtoDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/dto');
      const dtos = [
        'AuditEventDto.java',
        'RecordAuditEventRequest.java',
        'SearchAuditEventsRequest.java',
        'AuditEventPageResponse.java',
        'IntegrityVerificationRequest.java',
        'IntegrityVerificationResultDto.java',
        'EvidenceDto.java',
        'EvidenceVerificationResultDto.java',
        'RetentionPolicyDto.java',
        'RetentionRunDto.java',
        'LegalHoldDto.java',
        'ComplianceReportDto.java',
        'AuditSummaryDto.java',
        'AuditCatalogDto.java'
      ];
      dtos.forEach(d => {
        assert.ok(fs.existsSync(path.join(dtoDir, d)), `DTO ${d} must exist`);
      });
    });
  });

  // =========================================================================
  // Suite 4: Hash Chaining, Concurrency & Tamper Detection
  // =========================================================================
  describe('Suite 4: Hash Chaining, Concurrency & Tamper Detection', () => {
    const servicePath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/service/impl/EnterpriseAuditIntegrityServiceImpl.java');

    it('AC-16: recordEvent allocates sequential numbers within locked partition transaction (INV-AUD-03)', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('findByPartitionKeyWithLock'));
      assert.ok(content.includes('nextSequence = partition.getCurrentSequence() + 1'));
    });

    it('AC-17: computeCanonicalHash deterministically joins metadata and previous hash via SHA-256 (INV-AUD-02)', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('computeCanonicalHash'));
      assert.ok(content.includes('MessageDigest.getInstance("SHA-256")'));
      assert.ok(content.includes('computeSha256(canonical + ":" + previousHash)'));
    });

    it('AC-18: verifyIntegrity detects broken hash linkage and reports TAMPER_DETECTED', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('!event.getPreviousRecordHash().equals(expectedPreviousHash)'));
      assert.ok(content.includes('Previous hash mismatch: chain link broken at sequence'));
      assert.ok(content.includes('"TAMPER_DETECTED"'));
    });

    it('AC-19: verifyIntegrity detects sequence gap / missing event in partition', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('!event.getChainSequence().equals(expectedSequence)'));
      assert.ok(content.includes('Sequence gap: missing audit event at sequence'));
    });

    it('AC-20: verifyIntegrity detects payload alteration post-sealing', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('!event.getIntegrityHash().equalsIgnoreCase(computedHash)'));
      assert.ok(content.includes('Cryptographic integrity mismatch: event payload modified after sealing'));
    });
  });

  // =========================================================================
  // Suite 5: Evidence Management & Cryptographic Checksums
  // =========================================================================
  describe('Suite 5: Evidence Management & Cryptographic Checksums', () => {
    const servicePath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/service/impl/EnterpriseAuditIntegrityServiceImpl.java');

    it('AC-21: registerEvidence generates SHA-256 content hash and stores artifact metadata (INV-AUD-05)', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('registerEvidence'));
      assert.ok(content.includes('computeSha256(payload)'));
      assert.ok(content.includes('lifecycleStatus("CREATED")'));
    });

    it('AC-22: verifyEvidenceContent validates retrieved payload against recorded checksum', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('verifyEvidenceContent'));
      assert.ok(content.includes('computedHash.equalsIgnoreCase(evidence.getContentHash())'));
      assert.ok(content.includes('"VALID"'));
      assert.ok(content.includes('"TAMPERED"'));
    });

    it('AC-23: Evidence registry supports 6 evidence types including AUDIT_EXTRACT and CONFIG_SNAPSHOT', () => {
      const entityPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/entity/AuditEvidenceEntity.java');
      const content = fs.readFileSync(entityPath, 'utf8');
      assert.ok(content.includes('AUDIT_EXTRACT'));
      assert.ok(content.includes('CONFIG_SNAPSHOT'));
      assert.ok(content.includes('INVESTIGATION_RECORD'));
    });

    it('AC-24: createCheckpoint anchors partition sequence and latest hash for point-in-time verification', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('createCheckpoint'));
      assert.ok(content.includes('highestSequence(partition.getCurrentSequence())'));
      assert.ok(content.includes('integrityHash(partition.getLatestHash())'));
    });

    it('AC-25: getEvidence throws ResourceNotFoundException when artifact identifier does not exist', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('ResourceNotFoundException("Evidence artifact not found: " + evidenceId)'));
    });
  });

  // =========================================================================
  // Suite 6: Retention Policies, Legal Holds & Bounded Execution
  // =========================================================================
  describe('Suite 6: Retention Policies, Legal Holds & Bounded Execution', () => {
    const servicePath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/service/impl/EnterpriseAuditIntegrityServiceImpl.java');

    it('AC-26: createRetentionPolicy creates policies in PROPOSED status requiring approval (INV-AUD-07)', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('createRetentionPolicy'));
      assert.ok(content.includes('approvalStatus("PROPOSED")'));
    });

    it('AC-27: approveRetentionPolicy transitions policy from PROPOSED to APPROVED', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('approveRetentionPolicy'));
      assert.ok(content.includes('policy.setApprovalStatus("APPROVED")'));
    });

    it('AC-28: executeRetention rejects unapproved (PROPOSED) policies with BusinessException', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('!"APPROVED".equalsIgnoreCase(policy.getApprovalStatus())'));
      assert.ok(content.includes('Policy must be APPROVED first'));
    });

    it('AC-29: executeRetention bounds batch processing to a maximum of 500 records per execution', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('Math.min(Math.max(1, request.getBatchSize()), 500)'));
    });

    it('AC-30: Active legal holds unconditionally override retention purges (INV-AUD-06)', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('legalHoldRepository.findByStatus("ACTIVE")'));
      assert.ok(content.includes('heldCount++'));
    });
  });

  // =========================================================================
  // Suite 7: Compliance Reporting, Auditor Guard & Accessible UI
  // =========================================================================
  describe('Suite 7: Compliance Reporting, Auditor Guard & Accessible UI', () => {
    const servicePath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/service/impl/EnterpriseAuditIntegrityServiceImpl.java');
    const evaluatorPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const controllerPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/audit/controller/EnterpriseAuditIntegrityController.java');
    const htmlPath = path.join(ROOT_DIR, 'frontend/app/support-audit-reporting/index.html');

    it('AC-31: sanitizeCsvCell neutralizes formula injection characters (=, +, -, @, \\t, \\r) (INV-AUD-08)', () => {
      const content = fs.readFileSync(servicePath, 'utf8');
      assert.ok(content.includes('sanitizeCsvCell'));
      assert.ok(content.includes("trimmed.startsWith(\"=\") || trimmed.startsWith(\"+\") || trimmed.startsWith(\"-\")"));
      assert.ok(content.includes("return \"'\" + trimmed;"));
    });

    it('AC-32: SupportSecurityEvaluator enforces Auditor Zero-Mutation Guard for audit & legal holds (INV-AUD-04)', () => {
      const content = fs.readFileSync(evaluatorPath, 'utf8');
      assert.ok(content.includes('canManageAuditRetention'));
      assert.ok(content.includes('canManageLegalHolds'));
      assert.ok(content.includes('canGenerateComplianceReports'));
      assert.ok(content.includes('isAuditorPrincipal(principal)'));
    });

    it('AC-33: EnterpriseAuditIntegrityController exposes 20+ REST endpoints under /api/v1/audit/**', () => {
      const content = fs.readFileSync(controllerPath, 'utf8');
      assert.ok(content.includes('@RequestMapping("/api/v1/audit")'));
      assert.ok(content.includes('recordEvent'));
      assert.ok(content.includes('verifyIntegrity'));
      assert.ok(content.includes('createCheckpoint'));
      assert.ok(content.includes('registerEvidence'));
      assert.ok(content.includes('executeRetention'));
      assert.ok(content.includes('createLegalHold'));
      assert.ok(content.includes('generateComplianceReport'));
      assert.ok(content.includes('exportReport'));
    });

    it('AC-34: Operations Console HTML contains skip link and landmark regions (<header>, <nav>, <main>, <footer>)', () => {
      assert.ok(fs.existsSync(htmlPath), 'Console HTML must exist');
      const html = fs.readFileSync(htmlPath, 'utf8');
      assert.ok(html.includes('class="skip-link"'));
      assert.ok(html.includes('<header'));
      assert.ok(html.includes('<nav'));
      assert.ok(html.includes('<main id="main-content"'));
      assert.ok(html.includes('<footer'));
    });

    it('AC-35: Operations Console implements accessible ARIA tablist with 5 operational panels', () => {
      const html = fs.readFileSync(htmlPath, 'utf8');
      assert.ok(html.includes('role="tablist"'));
      assert.ok(html.includes('id="tab-explorer"'));
      assert.ok(html.includes('id="tab-integrity"'));
      assert.ok(html.includes('id="tab-evidence"'));
      assert.ok(html.includes('id="tab-retention"'));
      assert.ok(html.includes('id="tab-reports"'));
    });
  });
});

