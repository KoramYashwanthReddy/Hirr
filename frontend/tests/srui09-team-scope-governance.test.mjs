/**
 * SRUI-09: Enterprise Support Team Membership, Ticket Assignment & Organizational Scope Integration Governance Test
 * Validates JPA entity persistence, repository contracts, schema parity, DTO scoping extensions,
 * tenant isolation boundaries, and fail-closed team membership enforcement.
 */

import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('SRUI-09 Support Team Membership & Organizational Scope Governance', () => {

  const teamEntityPath = path.resolve('src/main/java/com/hyrrapp/modules/support/team/entity/SupportTeamEntity.java');
  const membershipEntityPath = path.resolve('src/main/java/com/hyrrapp/modules/support/team/entity/SupportTeamMembershipEntity.java');
  const auditEntityPath = path.resolve('src/main/java/com/hyrrapp/modules/support/team/entity/SupportTeamAuditLogEntity.java');

  const teamRepoPath = path.resolve('src/main/java/com/hyrrapp/modules/support/team/repository/SupportTeamRepository.java');
  const membershipRepoPath = path.resolve('src/main/java/com/hyrrapp/modules/support/team/repository/SupportTeamMembershipRepository.java');
  const auditRepoPath = path.resolve('src/main/java/com/hyrrapp/modules/support/team/repository/SupportTeamAuditLogRepository.java');

  const schemaSqlPath = path.resolve('src/main/resources/db/migration/V1_57__consolidate_manual_modules_baseline.sql');
  const teamServiceImplPath = path.resolve('src/main/java/com/hyrrapp/modules/support/team/service/impl/SupportTeamServiceImpl.java');
  const assignmentServiceImplPath = path.resolve('src/main/java/com/hyrrapp/modules/support/assignment/service/impl/SupportAssignmentServiceImpl.java');

  const ticketDtoPath = path.resolve('src/main/java/com/hyrrapp/modules/support/ticket/dto/TicketDto.java');
  const assignReqPath = path.resolve('src/main/java/com/hyrrapp/modules/support/assignment/dto/AssignTicketRequest.java');
  const transferReqPath = path.resolve('src/main/java/com/hyrrapp/modules/support/assignment/dto/TransferTicketRequest.java');
  const currentAssignDtoPath = path.resolve('src/main/java/com/hyrrapp/modules/support/assignment/dto/CurrentAssignmentDto.java');
  const ownershipRecordDtoPath = path.resolve('src/main/java/com/hyrrapp/modules/support/assignment/dto/TicketOwnershipRecordDto.java');

  it('Suite 1: JPA Entities for Support Teams, Memberships, and Audit Logs', () => {
    assert.strictEqual(fs.existsSync(teamEntityPath), true, 'SupportTeamEntity.java must exist');
    assert.strictEqual(fs.existsSync(membershipEntityPath), true, 'SupportTeamMembershipEntity.java must exist');
    assert.strictEqual(fs.existsSync(auditEntityPath), true, 'SupportTeamAuditLogEntity.java must exist');

    const teamContent = fs.readFileSync(teamEntityPath, 'utf8');
    assert.ok(teamContent.includes('name = "support_teams"') || teamContent.includes('name="support_teams"'), 'Must map to table support_teams');
    assert.ok(teamContent.includes('private String teamId;'), 'Must define teamId');
    assert.ok(teamContent.includes('private SupportScopeType scopeType;'), 'Must define scopeType');
    assert.ok(teamContent.includes('private String scopeId;'), 'Must define scopeId');

    const membershipContent = fs.readFileSync(membershipEntityPath, 'utf8');
    assert.ok(membershipContent.includes('name = "support_team_memberships"') || membershipContent.includes('name="support_team_memberships"'), 'Must map to table support_team_memberships');
    assert.ok(membershipContent.includes('private String membershipId;'), 'Must define membershipId');
    assert.ok(membershipContent.includes('private String teamId;'), 'Must define teamId');
    assert.ok(membershipContent.includes('private Long userId;'), 'Must define userId');
    assert.ok(membershipContent.includes('private String teamRole;'), 'Must define teamRole');
    assert.ok(membershipContent.includes('private String status;'), 'Must define status');

    const auditContent = fs.readFileSync(auditEntityPath, 'utf8');
    assert.ok(auditContent.includes('name = "support_team_audit_log"') || auditContent.includes('name="support_team_audit_log"'), 'Must map to table support_team_audit_log');
    assert.ok(auditContent.includes('private String auditId;'), 'Must define auditId');
    assert.ok(auditContent.includes('private String entityType;'), 'Must define entityType');
    assert.ok(auditContent.includes('private String action;'), 'Must define action');
  });

  it('Suite 2: Spring Data JPA Repositories for Team Domain', () => {
    assert.strictEqual(fs.existsSync(teamRepoPath), true, 'SupportTeamRepository.java must exist');
    assert.strictEqual(fs.existsSync(membershipRepoPath), true, 'SupportTeamMembershipRepository.java must exist');
    assert.strictEqual(fs.existsSync(auditRepoPath), true, 'SupportTeamAuditLogRepository.java must exist');

    const teamRepo = fs.readFileSync(teamRepoPath, 'utf8');
    assert.ok(teamRepo.includes('extends JpaRepository<SupportTeamEntity, Long>'), 'SupportTeamRepository must extend JpaRepository');
    assert.ok(teamRepo.includes('findByScopeType'), 'Must declare findByScopeType');
    assert.ok(teamRepo.includes('findByScopeTypeAndScopeId'), 'Must declare findByScopeTypeAndScopeId');

    const memRepo = fs.readFileSync(membershipRepoPath, 'utf8');
    assert.ok(memRepo.includes('extends JpaRepository<SupportTeamMembershipEntity, Long>'), 'SupportTeamMembershipRepository must extend JpaRepository');
    assert.ok(memRepo.includes('findByUserId'), 'Must declare findByUserId');
    assert.ok(memRepo.includes('findByTeamId'), 'Must declare findByTeamId');
    assert.ok(memRepo.includes('existsByTeamIdAndUserIdAndStatus'), 'Must declare existsByTeamIdAndUserIdAndStatus');

    const auditRepo = fs.readFileSync(auditRepoPath, 'utf8');
    assert.ok(auditRepo.includes('extends JpaRepository<SupportTeamAuditLogEntity, Long>'), 'SupportTeamAuditLogRepository must extend JpaRepository');
    assert.ok(auditRepo.includes('findByTeamIdOrderByTimestampDesc'), 'Must declare findByTeamIdOrderByTimestampDesc');
  });

  it('Suite 3: Database Schema Parity in schema.sql for V234_1 Tables', () => {
    assert.strictEqual(fs.existsSync(schemaSqlPath), true, 'schema.sql must exist');
    const schemaSql = fs.readFileSync(schemaSqlPath, 'utf8');

    assert.ok(schemaSql.includes('CREATE TABLE IF NOT EXISTS support_teams'), 'schema.sql must declare support_teams');
    assert.ok(schemaSql.includes('CREATE TABLE IF NOT EXISTS support_team_memberships'), 'schema.sql must declare support_team_memberships');
    assert.ok(schemaSql.includes('CREATE TABLE IF NOT EXISTS support_team_audit_log'), 'schema.sql must declare support_team_audit_log');
    assert.ok(schemaSql.includes('idx_stm_user_id'), 'schema.sql must declare idx_stm_user_id');
    assert.ok(schemaSql.includes('uk_support_team_name_scope'), 'schema.sql must declare uk_support_team_name_scope');
  });

  it('Suite 4: DTO Scoping & Team Assignment Extensions', () => {
    const ticketDto = fs.readFileSync(ticketDtoPath, 'utf8');
    assert.ok(ticketDto.includes('private String assignedTeamId;'), 'TicketDto must define assignedTeamId');
    assert.ok(ticketDto.includes('private String assignedTeamName;'), 'TicketDto must define assignedTeamName');

    const assignReq = fs.readFileSync(assignReqPath, 'utf8');
    assert.ok(assignReq.includes('private String targetTeamId;'), 'AssignTicketRequest must define targetTeamId');

    const transferReq = fs.readFileSync(transferReqPath, 'utf8');
    assert.ok(transferReq.includes('private String targetTeamId;'), 'TransferTicketRequest must define targetTeamId');

    const currentDto = fs.readFileSync(currentAssignDtoPath, 'utf8');
    assert.ok(currentDto.includes('private String assignedTeamId;'), 'CurrentAssignmentDto must define assignedTeamId');
    assert.ok(currentDto.includes('private String assignedTeamName;'), 'CurrentAssignmentDto must define assignedTeamName');

    const ownershipDto = fs.readFileSync(ownershipRecordDtoPath, 'utf8');
    assert.ok(ownershipDto.includes('private String previousTeamId;'), 'TicketOwnershipRecordDto must define previousTeamId');
    assert.ok(ownershipDto.includes('private String newTeamId;'), 'TicketOwnershipRecordDto must define newTeamId');
  });

  it('Suite 5: Scope Validation & Fail-Closed Boundaries in Services', () => {
    const teamService = fs.readFileSync(teamServiceImplPath, 'utf8');
    assert.ok(teamService.includes('Company-scoped team requires a non-blank scopeId'), 'Must enforce COMPANY scope requires scopeId');
    assert.ok(teamService.includes('scopeId must be null or blank for GLOBAL teams'), 'Must enforce GLOBAL scope must not have scopeId');
    assert.ok(teamService.includes('canUserAccessTeamScope'), 'Must implement canUserAccessTeamScope');
    assert.ok(teamService.includes('isUserMemberOfTeam'), 'Must implement isUserMemberOfTeam');

    const assignService = fs.readFileSync(assignmentServiceImplPath, 'utf8');
    assert.ok(assignService.includes('is not an active member of destination team'), 'Must validate target agent is active member of destination team');
    assert.ok(assignService.includes('does not match ticket company'), 'Must validate cross-company boundary');
    assert.ok(assignService.includes('TRANSFER_TEAM'), 'Must support TRANSFER_TEAM operation');
  });
});
