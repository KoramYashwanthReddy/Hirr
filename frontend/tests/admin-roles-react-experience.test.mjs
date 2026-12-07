import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd().endsWith('frontend') ? path.resolve(process.cwd(), '..') : process.cwd();
const frontendDir = path.join(projectRoot, 'frontend');
const rolesDir = path.join(frontendDir, 'src', 'features', 'roles');

const systemRoles = [
  { folder: 'system-admin', page: 'SystemAdminDashboardPage.tsx', route: '/system-admin', role: 'SYSTEM_ADMIN' },
  { folder: 'security-admin', page: 'SecurityAdminDashboardPage.tsx', route: '/security-admin', role: 'SECURITY_ADMIN' },
  { folder: 'compliance-admin', page: 'ComplianceAdminDashboardPage.tsx', route: '/compliance-admin', role: 'COMPLIANCE_ADMIN' },
  { folder: 'audit-admin', page: 'AuditAdminDashboardPage.tsx', route: '/audit-admin', role: 'AUDIT_ADMIN' },
  { folder: 'finance-admin', page: 'FinanceAdminDashboardPage.tsx', route: '/finance-admin', role: 'FINANCE_ADMIN' },
];

const companyRoles = [
  'company-owner',
  'company-admin',
  'recruiter',
  'hiring-manager',
  'interviewer',
];

const userRoles = [
  'candidate',
  'user',
];

test('1. Roles Main Directory & Category Separation (system-roles, company-roles, users)', () => {
  assert.ok(fs.existsSync(rolesDir), 'features/roles directory must exist');
  assert.ok(fs.existsSync(path.join(rolesDir, 'system-roles')), 'roles/system-roles directory must exist');
  assert.ok(fs.existsSync(path.join(rolesDir, 'company-roles')), 'roles/company-roles directory must exist');
  assert.ok(fs.existsSync(path.join(rolesDir, 'users')), 'roles/users directory must exist');
  assert.ok(fs.existsSync(path.join(rolesDir, 'index.ts')), 'roles/index.ts barrel must exist');
});

test('2. System Roles UI Canonical Structure & Strict Complexity Limits (rules/ui/limits.md)', () => {
  const sysDir = path.join(rolesDir, 'system-roles');
  const requiredSubdirs = ['api', 'components', 'data', 'hooks', 'pages', 'styles', 'types'];

  for (const feat of systemRoles) {
    const featPath = path.join(sysDir, feat.folder);
    assert.ok(fs.existsSync(featPath), `System role ${feat.folder} must exist`);

    for (const sub of requiredSubdirs) {
      const dirPath = path.join(featPath, sub);
      assert.ok(fs.existsSync(dirPath), `Subdirectory ${sub}/ must exist under ${feat.folder}`);
    }

    const barrelFile = path.join(featPath, 'index.ts');
    assert.ok(fs.existsSync(barrelFile), `${feat.folder}/index.ts barrel file must exist`);

    const pageFile = path.join(featPath, 'pages', feat.page);
    assert.ok(fs.existsSync(pageFile), `Page ${feat.page} must exist`);
    const pageLines = fs.readFileSync(pageFile, 'utf8').split('\n').length;
    assert.ok(pageLines <= 80, `${feat.page} must be <= 80 lines (has ${pageLines})`);

    // Verify file limits
    const checkDir = (dir) => {
      const entries = fs.readdirSync(dir, { withFileTypes: true });
      for (const ent of entries) {
        const fullPath = path.join(dir, ent.name);
        if (ent.isDirectory()) {
          checkDir(fullPath);
        } else if (ent.name.endsWith('.tsx')) {
          const lines = fs.readFileSync(fullPath, 'utf8').split('\n').length;
          assert.ok(lines <= 250, `${fullPath} exceeds 250 lines (has ${lines} lines)`);
        } else if (ent.name.endsWith('.ts') && !ent.name.endsWith('.d.ts') && !fullPath.includes('types') && !fullPath.includes('data')) {
          const lines = fs.readFileSync(fullPath, 'utf8').split('\n').length;
          assert.ok(lines <= 150, `${fullPath} exceeds 150 lines (has ${lines} lines)`);
        }
      }
    };
    checkDir(featPath);
  }
});

test('3. Company role workspaces have React pages and routed entry points', () => {
  const compDir = path.join(rolesDir, 'company-roles');
  const requiredSubdirs = ['api', 'components', 'data', 'hooks', 'pages', 'styles', 'types'];
  const pageNames = {
    'company-owner': 'OwnerDashboardPage.tsx',
    'company-admin': 'CompanyAdminWorkspacePage.tsx',
    'recruiter': 'RecruiterWorkspacePage.tsx',
    'hiring-manager': 'HiringManagerWorkspacePage.tsx',
    'interviewer': 'InterviewerWorkspacePage.tsx',
  };
  const routes = fs.readFileSync(path.join(frontendDir, 'src', 'app', 'routes.tsx'), 'utf8');

  for (const role of companyRoles) {
    const rolePath = path.join(compDir, role);
    assert.ok(fs.existsSync(rolePath), `Company role ${role} directory must exist`);

    for (const sub of requiredSubdirs) {
      const dirPath = path.join(rolePath, sub);
      assert.ok(fs.existsSync(dirPath), `${role}/${sub} directory must exist`);
    }

    const pageName = pageNames[role];
    assert.ok(fs.existsSync(path.join(rolePath, 'pages', pageName)), `${role} must have a workspace page`);
    assert.ok(routes.includes(pageName.replace('.tsx', '')), `${role} workspace page must be routed`);
    assert.ok(routes.includes(`/${role}/`), `${role} must have a role-scoped route`);
  }
});

test('4. Users Folder Structure Only — Zero UI in React', () => {
  const usersDir = path.join(rolesDir, 'users');
  const requiredSubdirs = ['api', 'components', 'data', 'hooks', 'pages', 'styles', 'types'];

  for (const role of userRoles) {
    const rolePath = path.join(usersDir, role);
    assert.ok(fs.existsSync(rolePath), `User role ${role} directory must exist`);

    for (const sub of requiredSubdirs) {
      const dirPath = path.join(rolePath, sub);
      assert.ok(fs.existsSync(dirPath), `${role}/${sub} directory must exist`);
    }

    // Verify zero UI files (.tsx) in users
    const checkNoUi = (dir) => {
      const entries = fs.readdirSync(dir, { withFileTypes: true });
      for (const ent of entries) {
        const fullPath = path.join(dir, ent.name);
        if (ent.isDirectory()) {
          checkNoUi(fullPath);
        } else {
          assert.ok(!ent.name.endsWith('.tsx'), `User role ${role} must not contain UI file ${ent.name}`);
        }
      }
    };
    checkNoUi(rolePath);
  }
});

test('5. React Router SPA Integration in routes.tsx (System Roles Only)', () => {
  const routesPath = path.join(frontendDir, 'src', 'app', 'routes.tsx');
  assert.ok(fs.existsSync(routesPath), 'routes.tsx must exist');
  const routesContent = fs.readFileSync(routesPath, 'utf8');

  for (const feat of systemRoles) {
    assert.ok(routesContent.includes(`path="${feat.route}"`), `routes.tsx must define route path="${feat.route}"`);
    assert.ok(routesContent.includes(feat.page.replace('.tsx', '')), `routes.tsx must render ${feat.page}`);
  }

  // Ensure no company-role workspace is mapped to React UI
  assert.ok(!routesContent.includes('/app/company-owner/verification'), 'Company role workspaces must not have React UI routes');
});

test('6. Auth Redirect Map & Spring Boot WebMvcConfig Forwarding', () => {
  const authDataPath = path.join(frontendDir, 'src', 'features', 'auth', 'data', 'auth.data.ts');
  const authData = fs.readFileSync(authDataPath, 'utf8');

  for (const feat of systemRoles) {
    assert.ok(
      authData.includes(`${feat.role}: '${feat.route}'`),
      `${feat.role} must route to ${feat.route} in auth.data.ts`
    );
  }

  const webMvcPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'config', 'WebMvcConfig.java');
  const webMvc = fs.readFileSync(webMvcPath, 'utf8');

  assert.ok(webMvc.includes('adminRoleConsoles'), 'WebMvcConfig must define adminRoleConsoles forwarding array');
  assert.ok(webMvc.includes('"system-admin"'), 'WebMvcConfig must forward system-admin');
  assert.ok(webMvc.includes('"security-admin"'), 'WebMvcConfig must forward security-admin');
  assert.ok(webMvc.includes('"compliance-admin"'), 'WebMvcConfig must forward compliance-admin');
  assert.ok(webMvc.includes('"audit-admin"'), 'WebMvcConfig must forward audit-admin');
  assert.ok(webMvc.includes('"finance-admin"'), 'WebMvcConfig must forward finance-admin');
});

test('7. Collapsible Left Navigation Bar & Layout with Enterprise System Admin Controls', () => {
  const sidebarPath = path.join(rolesDir, 'system-roles', 'components', 'AdminSidebar.tsx');
  const layoutPath = path.join(rolesDir, 'system-roles', 'components', 'AdminConsoleLayout.tsx');
  const navDataPath = path.join(rolesDir, 'system-roles', 'data', 'admin-sidebar.data.ts');

  assert.ok(fs.existsSync(sidebarPath), 'AdminSidebar.tsx must exist');
  assert.ok(fs.existsSync(layoutPath), 'AdminConsoleLayout.tsx must exist');
  assert.ok(fs.existsSync(navDataPath), 'admin-sidebar.data.ts must exist');

  const sidebarContent = fs.readFileSync(sidebarPath, 'utf8');
  const navData = fs.readFileSync(navDataPath, 'utf8');
  const layoutContent = fs.readFileSync(layoutPath, 'utf8');

  // Verify file length limits (rules/ui/limits.md)
  const sidebarLines = sidebarContent.split('\n').length;
  const layoutLines = layoutContent.split('\n').length;
  assert.ok(sidebarLines <= 250, `AdminSidebar.tsx must be <= 250 lines (has ${sidebarLines})`);
  assert.ok(layoutLines <= 250, `AdminConsoleLayout.tsx must be <= 250 lines (has ${layoutLines})`);

  // Verify required buttons in navigation data
  const requiredButtons = [
    'Dashboard',
    'Users',
    'Companies',
    'Company Verification',
    'Billings',
    'Security',
    'Compliance',
    'Audit Logs',
  ];

  for (const btn of requiredButtons) {
    assert.ok(navData.includes(btn), `Navigation data must define '${btn}' button`);
  }

  // Verify collapsibility
  assert.ok(sidebarContent.includes('isCollapsed'), 'Sidebar must support isCollapsed state');
  assert.ok(sidebarContent.includes('onToggleCollapse'), 'Sidebar must provide onToggleCollapse handler');
  assert.ok(layoutContent.includes('localStorage'), 'Layout must persist sidebar collapse preference');
});

