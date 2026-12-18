import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { resolve } from 'node:path';

const projectRoot = process.cwd();

test('SRUI-07 Support Role Initializer Governance', () => {
  const file = resolve(projectRoot, 'src/main/java/com/hyrrapp/modules/support/identity/service/SupportRoleInitializer.java');
  assert.ok(existsSync(file), 'SupportRoleInitializer.java must exist');

  const content = readFileSync(file, 'utf-8');
  assert.match(content, /@Component/);
  assert.match(content, /@Order\(40\)/);
  assert.match(content, /implements CommandLineRunner/);
  assert.match(content, /SUPPORT_AGENT.*SUPPORT_SPECIALIST.*SUPPORT_MANAGER.*SUPPORT_ADMIN.*SUPPORT_AUDITOR/s, 'Must define canonical approved roles');
  assert.match(content, /isApprovedRole\(/, 'Must provide approval verification method');
  assert.match(content, /provisionBootstrapSupportAdmin\(/, 'Must provide idempotent bootstrap admin method');
  assert.doesNotMatch(content, /admin@hyrrapp\.com.*password/i, 'Must not embed hardcoded passwords');
});

test('SRUI-07 UserPrincipal & CustomUserDetailsService Authority Bridge Governance', () => {
  const principalFile = resolve(projectRoot, 'src/main/java/com/hyrrapp/modules/auth/security/UserPrincipal.java');
  assert.ok(existsSync(principalFile), 'UserPrincipal.java must exist');

  const principalContent = readFileSync(principalFile, 'utf-8');
  assert.match(principalContent, /supportRoles/, 'UserPrincipal must store supportRoles');
  assert.match(principalContent, /"ROLE_" \+ roleName/, 'UserPrincipal must bridge support roles as GrantedAuthority');
  assert.match(principalContent, /hasSupportRole\(/, 'UserPrincipal must provide hasSupportRole helper');

  const detailsFile = resolve(projectRoot, 'src/main/java/com/hyrrapp/modules/auth/security/CustomUserDetailsService.java');
  assert.ok(existsSync(detailsFile), 'CustomUserDetailsService.java must exist');

  const detailsContent = readFileSync(detailsFile, 'utf-8');
  assert.match(detailsContent, /supportRoleAssignmentRepository/);
  assert.match(detailsContent, /findActiveAssignmentsForUser/);
  assert.match(detailsContent, /UserPrincipal\.create\(user, memberships, supportRoles, securityProfileNonLocked\)/);
});

test('SRUI-07 Role Lifecycle & Permanently Revoked Guard Governance', () => {
  const serviceFile = resolve(projectRoot, 'src/main/java/com/hyrrapp/modules/support/identity/service/impl/SupportIdentityServiceImpl.java');
  assert.ok(existsSync(serviceFile), 'SupportIdentityServiceImpl.java must exist');

  const serviceContent = readFileSync(serviceFile, 'utf-8');
  assert.match(serviceContent, /REVOKED.*Cannot change status of a permanently REVOKED assignment/s, 'Must prevent mutation of REVOKED assignments');
  assert.match(serviceContent, /SupportRole\.valueOf/, 'Must validate role against canonical SupportRole enum');
});
