import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

export const PROJECT_ROOT = process.cwd();
export const SUPPORT_ROLES_ROOT = path.join(
  PROJECT_ROOT,
  'frontend',
  'src',
  'features',
  'roles',
  'system-roles',
  'support-roles',
);

export const SUPPORT_ROLE_MAP = {
  'support-agent': {
    roleId: 'SUPPORT_AGENT',
    dir: 'support-agent',
    route: '/app/support-agent/',
    page: 'SupportAgentWorkspacePage.tsx',
  },
  'support-team-lead': {
    roleId: 'SUPPORT_TEAM_LEAD',
    dir: 'support-team-lead',
    route: '/app/support-team-lead/',
    page: 'SupportTeamLeadDashboardPage.tsx',
  },
  'support-lead': {
    roleId: 'SUPPORT_LEAD',
    dir: 'support-lead',
    route: '/app/support-lead/',
    page: 'SupportLeadDashboardPage.tsx',
  },
  'support-manager': {
    roleId: 'SUPPORT_MANAGER',
    dir: 'support-manager',
    route: '/app/support-manager/',
    page: 'SupportManagerDashboardPage.tsx',
  },
  'support-admin': {
    roleId: 'SUPPORT_ADMIN',
    dir: 'support-admin',
    route: '/app/support-admin/',
    page: 'SupportAdminDashboardPage.tsx',
  },
  'support-specialist': {
    roleId: 'SUPPORT_SPECIALIST',
    dir: 'support-specialist',
    route: '/app/support-specialist/',
    page: 'SupportSpecialistDashboardPage.tsx',
  },
  'support-auditor': {
    roleId: 'SUPPORT_AUDITOR',
    dir: 'support-auditor',
    route: '/app/support-auditor/',
    page: 'SupportAuditorDashboardPage.tsx',
  },
  'technical-support-specialist': {
    roleId: 'TECHNICAL_SUPPORT_SPECIALIST',
    dir: 'technical-support-specialist',
    route: '/app/technical-support-specialist/',
    page: 'TechnicalSupportDashboardPage.tsx',
  },
  'billing-support-specialist': {
    roleId: 'BILLING_SUPPORT_SPECIALIST',
    dir: 'billing-support-specialist',
    route: '/app/billing-support-specialist/',
    page: 'BillingSupportDashboardPage.tsx',
  },
  'trust-safety-specialist': {
    roleId: 'TRUST_SAFETY_SPECIALIST',
    dir: 'trust-safety-specialist',
    route: '/app/trust-safety-specialist/',
    page: 'TrustSafetyDashboardPage.tsx',
  },
  'escalation-manager': {
    roleId: 'ESCALATION_MANAGER',
    dir: 'escalation-manager',
    route: '/app/escalation-manager/',
    page: 'EscalationManagerDashboardPage.tsx',
  },
  'customer-success-manager': {
    roleId: 'CUSTOMER_SUCCESS_MANAGER',
    dir: 'customer-success-manager',
    route: '/app/customer-success-manager/',
    page: 'CustomerSuccessDashboardPage.tsx',
  },
  'support-quality-auditor': {
    roleId: 'SUPPORT_QUALITY_AUDITOR',
    dir: 'support-quality-auditor',
    route: '/app/support-quality-auditor/',
    page: 'SupportQualityAuditorDashboardPage.tsx',
  },
};

export function walkFiles(dir, exts = ['.ts', '.tsx', '.css'], out = []) {
  if (!fs.existsSync(dir)) return out;
  for (const ent of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, ent.name);
    if (ent.isDirectory()) walkFiles(full, exts, out);
    else if (exts.some((ext) => ent.name.endsWith(ext))) out.push(full);
  }
  return out;
}

export function readSupportRoleCorpus(roleFolder, includeCommonAndModules = true) {
  const dirs = [path.join(SUPPORT_ROLES_ROOT, roleFolder)];
  if (includeCommonAndModules) {
    dirs.push(path.join(SUPPORT_ROLES_ROOT, 'common'));
    dirs.push(path.join(SUPPORT_ROLES_ROOT, 'modules'));
  }
  return dirs
    .flatMap((d) => walkFiles(d))
    .map((f) => fs.readFileSync(f, 'utf8'))
    .join('\n');
}

export function assertSupportRoleWorkspace(roleKey) {
  const meta = SUPPORT_ROLE_MAP[roleKey];
  assert.ok(meta, `Unknown support role mapping: ${roleKey}`);
  const roleDir = path.join(SUPPORT_ROLES_ROOT, meta.dir);
  assert.ok(fs.existsSync(roleDir), `React role directory must exist: ${roleDir}`);
  assert.ok(fs.existsSync(path.join(roleDir, 'index.ts')), `${meta.dir}/index.ts must exist`);
  assert.ok(fs.existsSync(path.join(roleDir, 'pages', meta.page)), `${meta.dir}/pages/${meta.page} must exist`);
  return roleDir;
}

export function assertSupportRoutesRegistered(roleKeys = Object.keys(SUPPORT_ROLE_MAP)) {
  const routesPath = path.join(PROJECT_ROOT, 'frontend', 'src', 'app', 'routes.tsx');
  const authDataPath = path.join(PROJECT_ROOT, 'frontend', 'src', 'features', 'auth', 'data', 'auth.data.ts');
  const routes = fs.readFileSync(routesPath, 'utf8');
  const authData = fs.readFileSync(authDataPath, 'utf8');
  for (const key of roleKeys) {
    const meta = SUPPORT_ROLE_MAP[key];
    assert.ok(meta, `Unknown role key: ${key}`);
    assert.ok(routes.includes(meta.route) || routes.includes(meta.page.replace('.tsx', '')), `routes.tsx must register ${meta.route}`);
    assert.ok(authData.includes(meta.roleId), `auth.data.ts must define ${meta.roleId}`);
  }
}

export function assertSupportSharedShellAndSecurity() {
  const httpPath = path.join(SUPPORT_ROLES_ROOT, 'common', 'api', 'support-http.ts');
  const shellPath = path.join(SUPPORT_ROLES_ROOT, 'common', 'components', 'SupportShell.tsx');
  const navPath = path.join(SUPPORT_ROLES_ROOT, 'common', 'data', 'support-nav.data.ts');
  assert.ok(fs.existsSync(httpPath), 'support-http.ts must exist');
  assert.ok(fs.existsSync(shellPath), 'SupportShell.tsx must exist');
  assert.ok(fs.existsSync(navPath), 'support-nav.data.ts must exist');
  const httpCode = fs.readFileSync(httpPath, 'utf8');
  assert.ok(httpCode.includes('Authorization') || httpCode.includes('Bearer') || httpCode.includes('credentials'), 'support-http.ts must carry auth credentials');
}

export function readCompanySupportReactCorpus() {
  const companyRoot = path.join(PROJECT_ROOT, 'frontend', 'src', 'features', 'roles', 'company-roles');
  const files = [
    path.join(companyRoot, 'common', 'api', 'company-support.api.ts'),
    path.join(companyRoot, 'common', 'api', 'company-support-portal.api.ts'),
    path.join(companyRoot, 'company-owner', 'pages', 'OwnerSupportPage.tsx'),
    path.join(companyRoot, 'company-owner', 'sections', 'OwnerSupportSection.tsx'),
  ].filter((f) => fs.existsSync(f));
  return files.map((f) => fs.readFileSync(f, 'utf8')).join('\n');
}

export function readAdminSupportTicketsCorpus() {
  const dir = path.join(PROJECT_ROOT, 'frontend', 'app', 'admin', 'support-tickets');
  return ['index.html', 'api.js', 'script.js', 'style.css']
    .map((f) => path.join(dir, f))
    .filter((f) => fs.existsSync(f))
    .map((f) => fs.readFileSync(f, 'utf8'))
    .join('\n');
}

export function assertSupportModuleReactSurface({
  roles = ['support-agent'],
  requiredApiPatterns = ['/api/v1/support/'],
  requireAuditorGuard = true,
}) {
  assertSupportSharedShellAndSecurity();
  assertSupportRoutesRegistered(roles);
  const corpus = roles.map((r) => {
    assertSupportRoleWorkspace(r);
    return readSupportRoleCorpus(r, true);
  }).join('\n');
  for (const pat of requiredApiPatterns) {
    assert.ok(corpus.includes(pat), `React support corpus for [${roles.join(',')}] must include ${pat}`);
  }
  if (requireAuditorGuard) {
    const auditorCorpus = readSupportRoleCorpus('support-auditor', false);
    assert.ok(!auditorCorpus.includes("method: 'DELETE'"), 'Support Auditor React UI must remain zero-mutation');
    const shell = fs.readFileSync(path.join(SUPPORT_ROLES_ROOT, 'common', 'components', 'SupportShell.tsx'), 'utf8');
    assert.ok(shell.includes('isAuthorized') && shell.includes('requiredRoles'), 'SupportShell must enforce role authorization');
  }
}
