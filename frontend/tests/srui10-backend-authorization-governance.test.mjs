/**
 * SRUI-10: Support Backend API Authorization, Resource-Level Access & Tenant Isolation Governance Test
 * Validates centralized security evaluation (SupportSecurityEvaluator), Spring Security perimeter configuration,
 * controller-level @PreAuthorize method security across all support modules, Anti-IDOR protections,
 * tenant isolation boundary enforcement, customer internal notes confidentiality, and auditor zero-mutation invariants.
 */

import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('SRUI-10 Support Backend API Authorization & Tenant Isolation Governance', () => {

  const evaluatorPath = path.resolve('src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
  const securityConfigPath = path.resolve('src/main/java/com/hyrrapp/config/SecurityConfig.java');
  const ticketControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/ticket/controller/SupportTicketController.java');
  const noteControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/notes/controller/SupportInternalNoteController.java');
  const assignmentControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/assignment/controller/SupportAssignmentController.java');
  const teamControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/team/controller/SupportTeamController.java');
  const identityControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/identity/controller/SupportIdentityController.java');
  const authControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/authorization/controller/SupportAuthorizationController.java');
  const attachmentControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportAttachmentController.java');
  const auditControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/audit/controller/SupportAuditController.java');
  const verificationControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/verification/controller/CustomerVerificationController.java');
  const conversationControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/conversation/controller/SupportConversationController.java');
  const queueControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/queue/controller/SupportQueueController.java');
  const routingControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/routing/controller/SupportRoutingController.java');
  const savedReplyControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/reply/controller/SupportSavedReplyController.java');
  const agentWorkspaceControllerPath = path.resolve('src/main/java/com/hyrrapp/modules/support/agent/workspace/controller/AgentWorkspaceController.java');

  it('Suite 1: Centralized Security Evaluator Architecture & Method Contracts', () => {
    assert.strictEqual(fs.existsSync(evaluatorPath), true, 'SupportSecurityEvaluator.java must exist');
    const evaluator = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(evaluator.includes('@Component("supportSecurity")'), 'Must define bean name supportSecurity');
    assert.ok(evaluator.includes('canAccessTicket(String ticketReference)'), 'Must declare canAccessTicket');
    assert.ok(evaluator.includes('canModifyTicket(String ticketReference)'), 'Must declare canModifyTicket');
    assert.ok(evaluator.includes('canCloseTicket(String ticketReference)'), 'Must declare canCloseTicket');
    assert.ok(evaluator.includes('canAssignTicket(String ticketReference)'), 'Must declare canAssignTicket');
    assert.ok(evaluator.includes('canReadInternalNotes(String ticketReference)'), 'Must declare canReadInternalNotes');
    assert.ok(evaluator.includes('canCreateInternalNote(String ticketReference)'), 'Must declare canCreateInternalNote');
    assert.ok(evaluator.includes('canReadAttachments(String ticketReference)'), 'Must declare canReadAttachments');
    assert.ok(evaluator.includes('canUploadAttachment(String ticketReference)'), 'Must declare canUploadAttachment');
    assert.ok(evaluator.includes('resolveUserCompanyScope(Long userId)'), 'Must declare resolveUserCompanyScope');
    assert.ok(evaluator.includes('canReadTeams()'), 'Must declare canReadTeams');
    assert.ok(evaluator.includes('canManageTeams()'), 'Must declare canManageTeams');
    assert.ok(evaluator.includes('canReadAudits()'), 'Must declare canReadAudits');
    assert.ok(evaluator.includes('canReadIdentity()'), 'Must declare canReadIdentity');
    assert.ok(evaluator.includes('canManageIdentity()'), 'Must declare canManageIdentity');
    assert.ok(evaluator.includes('canReadAuthorization()'), 'Must declare canReadAuthorization');
    assert.ok(evaluator.includes('canManageAuthorization()'), 'Must declare canManageAuthorization');
    assert.ok(evaluator.includes('canManageQueues()'), 'Must declare canManageQueues');
    assert.ok(evaluator.includes('canManageRoutingRules()'), 'Must declare canManageRoutingRules');
  });

  it('Suite 2: Spring Security Perimeter URL Authorization Mapping', () => {
    assert.strictEqual(fs.existsSync(securityConfigPath), true, 'SecurityConfig.java must exist');
    const config = fs.readFileSync(securityConfigPath, 'utf8');

    assert.ok(config.includes('/api/v1/support/audit/**'), 'Must configure /api/v1/support/audit/**');
    assert.ok(config.includes('/api/v1/support/identity/**'), 'Must configure /api/v1/support/identity/**');
    assert.ok(config.includes('/api/v1/support/authorization/**'), 'Must configure /api/v1/support/authorization/**');
    assert.ok(config.includes('/api/v1/support/teams/**'), 'Must configure /api/v1/support/teams/**');
    assert.ok(config.includes('/api/v1/support/verification/**'), 'Must configure /api/v1/support/verification/**');
    assert.ok(config.includes('/api/v1/support/tickets/*/internal-notes/**'), 'Must configure internal notes perimeter matcher');
  });

  it('Suite 3: Support Controllers Method-Level @PreAuthorize Coverage', () => {
    // Ticket Controller
    const ticketCtrl = fs.readFileSync(ticketControllerPath, 'utf8');
    assert.ok(ticketCtrl.includes('@PreAuthorize("@supportSecurity.canAccessTicket(#reference)")'), 'Ticket GET must use canAccessTicket');
    assert.ok(ticketCtrl.includes('@PreAuthorize("@supportSecurity.canModifyTicket(#reference)")'), 'Ticket mutation must use canModifyTicket');

    // Internal Note Controller
    const noteCtrl = fs.readFileSync(noteControllerPath, 'utf8');
    assert.ok(noteCtrl.includes('@PreAuthorize("@supportSecurity.canReadInternalNotes(#ticketReference)")'), 'Internal note read must use canReadInternalNotes');
    assert.ok(noteCtrl.includes('@PreAuthorize("@supportSecurity.canCreateInternalNote(#ticketReference)")'), 'Internal note create must use canCreateInternalNote');

    // Assignment Controller
    const assignCtrl = fs.readFileSync(assignmentControllerPath, 'utf8');
    assert.ok(assignCtrl.includes('@PreAuthorize("@supportSecurity.canAssignTicket(#ticketReference)")'), 'Assignment PUT must use canAssignTicket');

    // Team Controller
    const teamCtrl = fs.readFileSync(teamControllerPath, 'utf8');
    assert.ok(teamCtrl.includes('@PreAuthorize("@supportSecurity.canReadTeams()")'), 'Team read must use canReadTeams');
    assert.ok(teamCtrl.includes('@PreAuthorize("@supportSecurity.canManageTeams()")'), 'Team mutate must use canManageTeams');

    // Identity Controller
    const identityCtrl = fs.readFileSync(identityControllerPath, 'utf8');
    assert.ok(identityCtrl.includes('@PreAuthorize("@supportSecurity.canReadIdentity()")'), 'Identity read must use canReadIdentity');
    assert.ok(identityCtrl.includes('@PreAuthorize("@supportSecurity.canManageIdentity()")'), 'Identity mutate must use canManageIdentity');

    // Authorization Controller
    const authCtrl = fs.readFileSync(authControllerPath, 'utf8');
    assert.ok(authCtrl.includes('@PreAuthorize("@supportSecurity.canReadAuthorization()")'), 'Auth read must use canReadAuthorization');

    // Attachment Controller
    const attachCtrl = fs.readFileSync(attachmentControllerPath, 'utf8');
    assert.ok(attachCtrl.includes('@PreAuthorize("@supportSecurity.canReadAttachments(#ticketReference)")'), 'Attachment read must use canReadAttachments');
    assert.ok(attachCtrl.includes('@PreAuthorize("@supportSecurity.canUploadAttachment(#ticketReference)")'), 'Attachment upload must use canUploadAttachment');

    // Audit Controller
    const auditCtrl = fs.readFileSync(auditControllerPath, 'utf8');
    assert.ok(auditCtrl.includes('@PreAuthorize("@supportSecurity.canReadAudits()")'), 'Audit read must use canReadAudits');

    // Verification Controller
    const verifCtrl = fs.readFileSync(verificationControllerPath, 'utf8');
    assert.ok(verifCtrl.includes("SUPPORT_SPECIALIST"), 'Verification controller must restrict to specialist+');

    // Conversation Controller
    const convCtrl = fs.readFileSync(conversationControllerPath, 'utf8');
    assert.ok(convCtrl.includes('@PreAuthorize("@supportSecurity.canAccessTicket(#ticketReference)")'), 'Conversation endpoints must use canAccessTicket');

    // Agent Workspace Controller
    const wsCtrl = fs.readFileSync(agentWorkspaceControllerPath, 'utf8');
    assert.ok(wsCtrl.includes('hasAnyRole(\'SUPPORT_AGENT\''), 'Workspace endpoints must restrict to support roles');
  });

  it('Suite 4: Auditor Zero-Mutation Invariant Enforcement', () => {
    const evaluator = fs.readFileSync(evaluatorPath, 'utf8');
    assert.ok(evaluator.includes('isAuditorOnly'), 'Evaluator must implement isAuditorOnly check');
    assert.ok(evaluator.includes('permOpt.get().isMutation() && isAuditorOnly(principal)'), 'Evaluator must block mutation permissions for auditor');

    const noteCtrl = fs.readFileSync(noteControllerPath, 'utf8');
    assert.ok(noteCtrl.includes('canCreateInternalNote'), 'Note creation must be guarded by canCreateInternalNote which rejects auditor');

    const assignCtrl = fs.readFileSync(assignmentControllerPath, 'utf8');
    assert.ok(assignCtrl.includes('canAssignTicket'), 'Assignment must be guarded by canAssignTicket which rejects auditor');
    assert.ok(assignCtrl.includes('hasAnyRole(\'SUPPORT_AGENT\', \'SUPPORT_SPECIALIST\', \'SUPPORT_MANAGER\', \'SUPPORT_ADMIN\', \'ADMIN\', \'SUPER_ADMIN\')'), 'Assignment delete/transfer must exclude SUPPORT_AUDITOR');
  });

  it('Suite 5: Tenant Isolation & Scope Pinning Verification', () => {
    const evaluator = fs.readFileSync(evaluatorPath, 'utf8');
    assert.ok(evaluator.includes('checkCompanyScopeMatch'), 'Evaluator must implement checkCompanyScopeMatch');
    assert.ok(evaluator.includes('Cross-tenant ticket read blocked'), 'Evaluator must log and deny cross-tenant ticket reads');

    const ticketCtrl = fs.readFileSync(ticketControllerPath, 'utf8');
    assert.ok(ticketCtrl.includes('supportSecurity.resolveUserCompanyScope'), 'Ticket controller must resolve user company scope to prevent tampering');

    const attachCtrl = fs.readFileSync(attachmentControllerPath, 'utf8');
    assert.ok(attachCtrl.includes('supportSecurity.resolveUserCompanyScope'), 'Attachment controller must pin company scope');
  });
});
