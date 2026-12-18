import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const REPO_ROOT = path.resolve('.');
const ARCH_CATALOG_PATH = path.join(REPO_ROOT, 'src/main/resources/architecture/advanced-identity-security-privileged-access-catalog.json');
const IMPLEMENTATION_MAP_PATH = path.join(REPO_ROOT, 'docs/audits/module122-implementation-map.md');
const MIGRATION_PATH = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_36__advanced_identity_security_privileged_access.sql');

test('Suite 1: Architecture Catalog & Core Invariants (AC-01 to AC-05)', async (t) => {
    // AC-01: Catalog exists and parses as valid JSON
    assert.ok(fs.existsSync(ARCH_CATALOG_PATH), 'Architecture catalog must exist');
    const catalog = JSON.parse(fs.readFileSync(ARCH_CATALOG_PATH, 'utf-8'));
    assert.equal(catalog.module.id, 122, 'Module ID must be 122');
    assert.equal(catalog.module.phase, 25, 'Phase must be 25');
    assert.match(catalog.module.name, /Advanced Identity Security/i, 'Module name must match');

    // AC-02: Implementation Map exists and references Module 122
    assert.ok(fs.existsSync(IMPLEMENTATION_MAP_PATH), 'Implementation map must exist');
    const mapContent = fs.readFileSync(IMPLEMENTATION_MAP_PATH, 'utf-8');
    assert.match(mapContent, /Module 122/i, 'Map must reference Module 122');
    assert.match(mapContent, /Phase.*25/i, 'Map must reference Phase 25');

    // AC-03: Invariants INV-IAM-01 through INV-IAM-08 defined
    const invariantCodes = catalog.invariants.map(i => i.code);
    for (let i = 1; i <= 8; i++) {
        const code = `INV-IAM-0${i}`;
        assert.ok(invariantCodes.includes(code), `Invariant ${code} must be present`);
    }

    // AC-04: Privileged operations identified
    assert.ok(Array.isArray(catalog.privilegedOperations), 'Privileged operations must be an array');
    const opCodes = catalog.privilegedOperations.map(o => o.operationCode);
    assert.ok(opCodes.includes('OP_ASSIGN_ADMIN_ROLE'));
    assert.ok(opCodes.includes('OP_SUSPEND_ACCOUNT'));
    assert.ok(opCodes.includes('OP_MODIFY_SECURITY_CONFIG'));

    // AC-05: Strict least privilege and anti-escalation strategy configured
    assert.equal(catalog.governance.architecturePattern, 'MODULAR_MONOLITH');
    assert.equal(catalog.governance.auditorZeroMutationGuard, true);
    assert.match(catalog.governance.antiEscalationStrategy, /Strict least privilege/i);
});

test('Suite 2: Database Migration V295_36 & Entities/Repositories (AC-06 to AC-10)', async (t) => {
    // AC-06: Flyway SQL migration exists
    assert.ok(fs.existsSync(MIGRATION_PATH), 'Migration V295_36 must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf-8');
    assert.match(sql, /iam_privileged_operation_policies/i);
    assert.match(sql, /iam_step_up_authorizations/i);
    assert.match(sql, /iam_privileged_access_requests/i);
    assert.match(sql, /iam_user_security_profiles/i);
    assert.match(sql, /iam_security_audit_ledger/i);

    // AC-07: Domain Entities exist
    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/iam/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'PrivilegedOperationPolicyEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'StepUpAuthorizationEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'PrivilegedAccessRequestEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'UserSecurityProfileEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'IamSecurityAuditLedgerEntity.java')));

    // AC-08: JPA Repositories exist
    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/iam/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'PrivilegedOperationPolicyRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'StepUpAuthorizationRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'PrivilegedAccessRequestRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'UserSecurityProfileRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'IamSecurityAuditLedgerRepository.java')));

    // AC-09: Indexes on foreign keys, tokens, statuses, and timestamps
    assert.match(sql, /idx_isua_user_scope/i);
    assert.match(sql, /idx_isua_expires_consumed/i);
    assert.match(sql, /idx_ipar_status/i);
    assert.match(sql, /idx_isal_actor/i);

    // AC-10: Seed records for privileged operations
    assert.match(sql, /OP_ASSIGN_ADMIN_ROLE/i);
    assert.match(sql, /OP_SUSPEND_ACCOUNT/i);
    assert.match(sql, /OP_MODIFY_SECURITY_CONFIG/i);
    assert.match(sql, /OP_TRANSFER_OWNERSHIP/i);
});

test('Suite 3: Multi-Layer Authorization & Anti-Privilege Escalation (AC-11 to AC-15)', async (t) => {
    const serviceImplPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/iam/service/impl/AdvancedIdentitySecurityServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImplPath, 'utf-8');

    // AC-11: assertPrivilegedOperation blocks self-modification (INV-IAM-02)
    assert.match(serviceContent, /disallowSelf\s*&&\s*targetUserId\s*!=\s*null\s*&&\s*actor\.getId\(\)\.equals\(targetUserId\)/);
    assert.match(serviceContent, /SELF_MODIFICATION_BLOCKED/);

    // AC-12: assignPrivilegedRole prevents non-SuperAdmin assigning SUPER_ADMIN (INV-IAM-02)
    assert.match(serviceContent, /newRole\s*==\s*Role\.SUPER_ADMIN\s*&&\s*!isSuperAdmin/);
    assert.match(serviceContent, /PRIVILEGE_ESCALATION_BLOCKED/);

    // AC-13: Critical Admin Protection: Prevents demoting last active Super Admin (INV-IAM-04)
    assert.match(serviceContent, /activeSuperAdmins\s*<=\s*1/);
    assert.match(serviceContent, /LAST_ADMIN_DEMOTION_BLOCKED/);

    // AC-14: Audit ledger records security events
    assert.match(serviceContent, /recordSecurityAudit\(/);

    // AC-15: Multi-layer enforcement referenced (INV-IAM-01)
    assert.match(serviceContent, /INV-IAM-01/);
});

test('Suite 4: Privileged Access Requests & Dual-Control Approvals (AC-16 to AC-20)', async (t) => {
    const serviceImplPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/iam/service/impl/AdvancedIdentitySecurityServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImplPath, 'utf-8');

    // AC-16: requestPrivilegedAccess creates request in PENDING status (INV-IAM-03)
    assert.match(serviceContent, /public PrivilegedAccessRequestDto requestPrivilegedAccess\(/);
    assert.match(serviceContent, /\.status\("PENDING"\)/);

    // AC-17: approvePrivilegedAccess enforces dual-control (approver != requester)
    assert.match(serviceContent, /request\.getRequesterId\(\)\.equals\(approver\.getId\(\)\)/);
    assert.match(serviceContent, /SELF_APPROVAL_BLOCKED/);

    // AC-18: Self-approval throws AccessDeniedException
    assert.match(serviceContent, /throw new AccessDeniedException\("Dual-control violation/);

    // AC-19: Expired request cannot be approved
    assert.match(serviceContent, /request\.isExpired\(\)/);

    // AC-20: Approved request records PRIVILEGED_ACCESS_APPROVED
    assert.match(serviceContent, /PRIVILEGED_ACCESS_APPROVED/);
});

test('Suite 5: Step-Up Reauthentication Assurance (AC-21 to AC-25)', async (t) => {
    const serviceImplPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/iam/service/impl/AdvancedIdentitySecurityServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImplPath, 'utf-8');

    // AC-21: Initiation cannot authorize access and step-up expires in five minutes (INV-IAM-05)
    assert.match(serviceContent, /public StepUpAuthTokenDto initiateStepUpReauth\(/);
    const initiation = serviceContent.split('public StepUpAuthTokenDto initiateStepUpReauth(')[1]
        .split('public StepUpAuthTokenDto verifyStepUpReauth(')[0];
    assert.doesNotMatch(initiation, /stepUpAuthorizationRepository\.save/);
    assert.match(serviceContent, /plus\(5,\s*ChronoUnit\.MINUTES\)/);

    // AC-22: verifyStepUpReauth verifies credentials and issues verified token
    assert.match(serviceContent, /public StepUpAuthTokenDto verifyStepUpReauth\(/);
    assert.match(serviceContent, /STEP_UP_REAUTH_VERIFIED/);

    // AC-23: Privileged operations require verified step-up token
    assert.match(serviceContent, /STEP_UP_REQUIRED/);

    // AC-24: Consumed step-up token cannot be reused
    assert.match(serviceContent, /token\.setConsumed\(true\)/);
    assert.match(serviceContent, /STEP_UP_TOKEN_INVALID/);

    // AC-25: StepUpAuthorizationEntity defines isValid() checking expiry and consumed
    const stepUpEntityPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/iam/entity/StepUpAuthorizationEntity.java');
    const stepUpContent = fs.readFileSync(stepUpEntityPath, 'utf-8');
    assert.match(stepUpContent, /public boolean isValid\(\)/);
    assert.match(stepUpContent, /Boolean\.FALSE\.equals\(consumed\)\s*&&\s*!isExpired\(\)/);
});

test('Suite 6: Account Lifecycle & Session Security (AC-26 to AC-30)', async (t) => {
    const serviceImplPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/iam/service/impl/AdvancedIdentitySecurityServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImplPath, 'utf-8');

    // AC-26: assertAccountActive checks inactive, suspended, or locked status (INV-IAM-06)
    assert.match(serviceContent, /public void assertAccountActive\(/);
    assert.match(serviceContent, /"SUSPENDED"\.equalsIgnoreCase/);
    assert.match(serviceContent, /"LOCKED"\.equalsIgnoreCase/);

    // AC-27: revokeAllUserSessionsOnCredentialChange invalidates tokens (INV-IAM-07)
    assert.match(serviceContent, /public void revokeAllUserSessionsOnCredentialChange\(/);
    assert.match(serviceContent, /tokenBlacklistService\.revokeAllOtherSessions/);

    // AC-28: JwtAuthenticationFilter checks session validity and enabled/non-locked status
    const filterPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/auth/security/JwtAuthenticationFilter.java');
    const filterContent = fs.readFileSync(filterPath, 'utf-8');
    assert.match(filterContent, /userSessionService\.isSessionValid/);
    assert.match(filterContent, /userDetails\.isEnabled\(\)\s*&&\s*userDetails\.isAccountNonLocked\(\)/);

    // AC-29: Cryptographic audit ledger computes SHA-256 (INV-IAM-08)
    assert.match(serviceContent, /calculateSha256/);
    assert.match(serviceContent, /MessageDigest\.getInstance\("SHA-256"\)/);

    // AC-30: Append-only audit ledger stores actor, target, scope, outcome, and digest
    const auditEntityPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/iam/entity/IamSecurityAuditLedgerEntity.java');
    const auditContent = fs.readFileSync(auditEntityPath, 'utf-8');
    assert.match(auditContent, /eventDigestSha256/);
    assert.match(auditContent, /outcome/);
});

test('Suite 7: Security Evaluator Hardening, Controller & Frontend Console (AC-31 to AC-35)', async (t) => {
    // AC-31: SupportSecurityEvaluator defines IAM methods
    const evaluatorPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evaluatorContent = fs.readFileSync(evaluatorPath, 'utf-8');
    assert.match(evaluatorContent, /canViewIamSecurityDashboard/);
    assert.match(evaluatorContent, /canManagePrivilegedAccess/);
    assert.match(evaluatorContent, /canApprovePrivilegedAccess/);

    // AC-32: Auditor Zero-Mutation Guard enforced
    assert.match(evaluatorContent, /Auditor Zero-Mutation Guard.*denied privileged access/);

    // AC-33: AdvancedIdentitySecurityController defines REST endpoints
    const controllerPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/iam/controller/AdvancedIdentitySecurityController.java');
    assert.ok(fs.existsSync(controllerPath));
    const controllerContent = fs.readFileSync(controllerPath, 'utf-8');
    assert.match(controllerContent, /@RequestMapping\("\/api\/v1\/support\/iam-security"\)/);
    assert.match(controllerContent, /@PreAuthorize\("@supportSecurityEvaluator\.canManagePrivilegedAccess\(\)"\)/);

    // AC-34: SecurityConfig secures iam-security endpoints
    const secConfigPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const secConfigContent = fs.readFileSync(secConfigPath, 'utf-8');
    assert.match(secConfigContent, /\/api\/v1\/support\/iam-security\/\*\*/);

    // AC-35: React Support Admin Console
    assertSupportModuleReactSurface({ roles: ['support-admin'], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

