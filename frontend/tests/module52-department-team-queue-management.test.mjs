import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const projectRoot = process.cwd();

test('AC-01: Module 52 Architecture Catalog (support-team-queue-catalog.json)', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/support-team-queue-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'support-team-queue-catalog.json must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_52');
    assert.equal(catalog.name, 'Support Team, Department & Specialist Queue Management');
    assert.equal(catalog.phase, 'PHASE_11_ADVANCED_SUPPORT_ADMINISTRATION');
    assert.ok(Array.isArray(catalog.departments), 'Departments array required');
    assert.ok(catalog.departments.length >= 7, 'Must define at least 7 canonical departments');

    const codes = catalog.departments.map(d => d.code);
    assert.ok(codes.includes('CUSTOMER_SUPPORT'), 'CUSTOMER_SUPPORT required');
    assert.ok(codes.includes('TECHNICAL_OPERATIONS'), 'TECHNICAL_OPERATIONS required');
    assert.ok(codes.includes('BILLING_OPERATIONS'), 'BILLING_OPERATIONS required');
    assert.ok(codes.includes('TRUST_SAFETY'), 'TRUST_SAFETY required');
    assert.ok(codes.includes('ESCALATION_OPERATIONS'), 'ESCALATION_OPERATIONS required');
    assert.ok(codes.includes('CUSTOMER_SUCCESS'), 'CUSTOMER_SUCCESS required');
    assert.ok(codes.includes('SUPPORT_QUALITY'), 'SUPPORT_QUALITY required');
});

test('AC-02: Database Migration Verification (V263_1)', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V263_1__support_departments_teams_and_specialist_queues.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V263_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_departments'), 'Must create support_departments table');
    assert.ok(sql.includes('department_id'), 'Must define department_id column');
    assert.ok(sql.includes('code VARCHAR(64) NOT NULL UNIQUE'), 'Must define unique code column');
    assert.ok(sql.includes('ALTER TABLE support_teams ADD COLUMN IF NOT EXISTS department_id'), 'Must add department_id to support_teams');
    assert.ok(sql.includes('ALTER TABLE support_queues ADD COLUMN IF NOT EXISTS department_id'), 'Must add department_id to support_queues');
    assert.ok(sql.includes('ALTER TABLE support_queues ADD COLUMN IF NOT EXISTS team_id'), 'Must add team_id to support_queues');
    assert.ok(sql.includes('ALTER TABLE support_queues ADD COLUMN IF NOT EXISTS specialist_role_requirement'), 'Must add specialist_role_requirement to support_queues');
});

test('AC-03: Department Entity and Repository Models', () => {
    const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/department/entity/SupportDepartmentEntity.java');
    const repoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/department/repository/SupportDepartmentRepository.java');

    assert.ok(fs.existsSync(entityPath), 'SupportDepartmentEntity exists');
    assert.ok(fs.existsSync(repoPath), 'SupportDepartmentRepository exists');

    const entityContent = fs.readFileSync(entityPath, 'utf8');
    assert.ok(entityContent.includes('departmentId'), 'departmentId field required');
    assert.ok(entityContent.includes('code'), 'code field required');
    assert.ok(entityContent.includes('parentDepartmentId'), 'parentDepartmentId field required');
});

test('AC-04: Department DTOs and Data Contracts', () => {
    const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/department/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SupportDepartmentDto.java')), 'SupportDepartmentDto exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateDepartmentRequest.java')), 'CreateDepartmentRequest exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'UpdateDepartmentRequest.java')), 'UpdateDepartmentRequest exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'UpdateDepartmentStatusRequest.java')), 'UpdateDepartmentStatusRequest exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'DepartmentSummaryDto.java')), 'DepartmentSummaryDto exists');
});

test('AC-05: Department Service Interface and Implementation', () => {
    const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/department/service/SupportDepartmentService.java');
    const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/department/service/impl/SupportDepartmentServiceImpl.java');

    assert.ok(fs.existsSync(servicePath), 'SupportDepartmentService exists');
    assert.ok(fs.existsSync(implPath), 'SupportDepartmentServiceImpl exists');

    const implContent = fs.readFileSync(implPath, 'utf8');
    assert.ok(implContent.includes('listDepartments('), 'listDepartments implemented');
    assert.ok(implContent.includes('createDepartment('), 'createDepartment implemented');
    assert.ok(implContent.includes('updateDepartment('), 'updateDepartment implemented');
    assert.ok(implContent.includes('updateDepartmentStatus('), 'updateDepartmentStatus implemented');
    assert.ok(implContent.includes('getDepartmentTeams('), 'getDepartmentTeams implemented');
    assert.ok(implContent.includes('getDepartmentQueues('), 'getDepartmentQueues implemented');
});

test('AC-06: Department REST Controller (/api/v1/support/departments)', () => {
    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/department/controller/SupportDepartmentController.java');
    assert.ok(fs.existsSync(controllerPath), 'SupportDepartmentController exists');

    const content = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(content.includes('@RequestMapping("/api/v1/support/departments")'), 'Base mapping must be /api/v1/support/departments');
    assert.ok(content.includes('@GetMapping'), 'List departments endpoint required');
    assert.ok(content.includes('@PostMapping'), 'Create department endpoint required');
    assert.ok(content.includes('@PutMapping("/{departmentId}")'), 'Update department endpoint required');
    assert.ok(content.includes('@PutMapping("/{departmentId}/status")'), 'Status update endpoint required');
});

test('AC-07: Security Evaluator Integration for Departments', () => {
    const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const content = fs.readFileSync(secPath, 'utf8');

    assert.ok(content.includes('canReadDepartments()'), 'canReadDepartments method required');
    assert.ok(content.includes('canManageDepartments()'), 'canManageDepartments method required');
});

test('AC-08: Auditor Zero-Mutation Guard for Department Operations', () => {
    const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const content = fs.readFileSync(secPath, 'utf8');

    const canManageIndex = content.indexOf('canManageDepartments()');
    assert.ok(canManageIndex !== -1);
    const slice = content.substring(canManageIndex, canManageIndex + 300);
    assert.ok(slice.includes('isAuditorOnly(principal)'), 'canManageDepartments must check isAuditorOnly');
});

test('AC-09: Department Uniqueness and Constraint Validation', () => {
    const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/department/service/impl/SupportDepartmentServiceImpl.java');
    const content = fs.readFileSync(implPath, 'utf8');

    assert.ok(content.includes('already exists'), 'Rejects duplicate code and name in scope');
    assert.ok(content.includes('cannot be its own parent'), 'Rejects self-referential parent');
});

test('AC-10: Safe Department Deactivation Invariant', () => {
    const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/department/service/impl/SupportDepartmentServiceImpl.java');
    const content = fs.readFileSync(implPath, 'utf8');

    assert.ok(content.includes('Cannot deactivate department'), 'Guards against deactivating department with active teams or queues');
});

test('AC-11: Team Department Reference Association', () => {
    const teamEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/team/entity/SupportTeamEntity.java');
    const teamDtoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/team/dto/SupportTeamDto.java');

    assert.ok(fs.readFileSync(teamEntityPath, 'utf8').includes('departmentId'), 'SupportTeamEntity has departmentId');
    assert.ok(fs.readFileSync(teamDtoPath, 'utf8').includes('departmentId'), 'SupportTeamDto has departmentId');
});

test('AC-12: Specialist Team Membership Lifecycle', () => {
    const teamServicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/team/service/impl/SupportTeamServiceImpl.java');
    const content = fs.readFileSync(teamServicePath, 'utf8');

    assert.ok(content.includes('addTeamMember('), 'addTeamMember exists');
    assert.ok(content.includes('updateMemberStatus('), 'updateMemberStatus exists');
    assert.ok(content.includes('getTeamMembers('), 'getTeamMembers exists');
});

test('AC-13: Specialist Queue Department and Team Association', () => {
    const queueDtoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/queue/dto/SupportQueueDto.java');
    const content = fs.readFileSync(queueDtoPath, 'utf8');

    assert.ok(content.includes('departmentId'), 'SupportQueueDto includes departmentId');
    assert.ok(content.includes('teamId'), 'SupportQueueDto includes teamId');
});

test('AC-14: Specialist Queue Role Requirement', () => {
    const queueDtoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/queue/dto/SupportQueueDto.java');
    const content = fs.readFileSync(queueDtoPath, 'utf8');

    assert.ok(content.includes('specialistRoleRequirement'), 'SupportQueueDto includes specialistRoleRequirement');
});

test('AC-15: Default System Queue Invariant (Cannot be deleted or disabled)', () => {
    const queueServiceImplPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/queue/service/impl/SupportQueueServiceImpl.java');
    const content = fs.readFileSync(queueServiceImplPath, 'utf8');

    assert.ok(content.includes('Cannot delete or disable the default system queue'), 'Guards default queue from deletion or disablement');
});

test('Module 52 React Support Surface, Routing & Auditor Zero-Mutation Guard', () => {
    assertSupportModuleReactSurface({ roles: ["support-admin","support-manager","support-team-lead"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});
