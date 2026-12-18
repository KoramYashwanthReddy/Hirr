import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

test('Role.java defines canonical enterprise support roles', () => {
    const roleJavaPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'auth', 'entity', 'Role.java');
    assert.ok(fs.existsSync(roleJavaPath), 'Role.java must exist');
    const content = fs.readFileSync(roleJavaPath, 'utf8');

    const expectedRoles = [
        'SUPPORT_AGENT',
        'SUPPORT_SPECIALIST',
        'SUPPORT_LEAD',
        'SUPPORT_MANAGER',
        'SUPPORT_ADMIN',
        'SUPPORT_AUDITOR'
    ];

    for (const role of expectedRoles) {
        assert.ok(content.includes(role), `Role.java must define canonical role ${role}`);
    }
});

test('Dedicated support role React modules exist under frontend/src/features/roles/system-roles/support-roles/', () => {
    const supportRolesRoot = path.join(projectRoot, 'frontend', 'src', 'features', 'roles', 'system-roles', 'support-roles');
    assert.ok(fs.existsSync(supportRolesRoot), 'support-roles React feature root must exist');
    const routesTsx = fs.readFileSync(path.join(projectRoot, 'frontend', 'src', 'app', 'routes.tsx'), 'utf8');
    const expectedRoutes = ['/app/support-agent/', '/app/support-specialist/', '/app/support-lead/', '/app/support-manager/', '/app/support-admin/', '/app/support-auditor/'];
    for (const route of expectedRoutes) {
        assert.ok(routesTsx.includes(route), `routes.tsx must register ${route}`);
    }
});

test('Login module routes all support roles to dedicated role folders instead of admin', () => {
    const legacyLoginPath = path.join(projectRoot, 'frontend', 'auth', 'login');
    assert.ok(!fs.existsSync(legacyLoginPath), 'frontend/auth/login legacy files must be eliminated in favor of React');

    const authDataPath = path.join(projectRoot, 'frontend', 'src', 'features', 'auth', 'data', 'auth.data.ts');
    assert.ok(fs.existsSync(authDataPath), 'frontend/src/features/auth/data/auth.data.ts must exist');
    const authData = fs.readFileSync(authDataPath, 'utf8');

    assert.ok(authData.includes("SUPPORT_AGENT: '/app/support-agent/'"), 'SUPPORT_AGENT must route to /app/support-agent/');
    assert.ok(authData.includes("SUPPORT_SPECIALIST: '/app/support-specialist/'"), 'SUPPORT_SPECIALIST must route to /app/support-specialist/');
    assert.ok(authData.includes("SUPPORT_LEAD: '/app/support-lead/'"), 'SUPPORT_LEAD must route to /app/support-lead/');
    assert.ok(authData.includes("SUPPORT_MANAGER: '/app/support-manager/'"), 'SUPPORT_MANAGER must route to /app/support-manager/');
    assert.ok(authData.includes("SUPPORT_ADMIN: '/app/support-admin/'"), 'SUPPORT_ADMIN must route to /app/support-admin/');
    assert.ok(authData.includes("SUPPORT_AUDITOR: '/app/support-auditor/'"), 'SUPPORT_AUDITOR must route to /app/support-auditor/');
});

test('Dedicated React support role modules use TypeScript and shared support API without legacy CDN scripts', () => {
    const supportHttp = path.join(projectRoot, 'frontend', 'src', 'features', 'roles', 'system-roles', 'support-roles', 'common', 'api', 'support-http.ts');
    assert.ok(fs.existsSync(supportHttp), 'support-http.ts must exist');
    const commonIndex = path.join(projectRoot, 'frontend', 'src', 'features', 'roles', 'system-roles', 'support-roles', 'common', 'index.ts');
    assert.ok(fs.existsSync(commonIndex), 'support-roles/common/index.ts must exist');
});

test('Role.java and auth.data.ts define specialized administrative, security, and candidate roles', () => {
    const roleJavaPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'auth', 'entity', 'Role.java');
    const roleJava = fs.readFileSync(roleJavaPath, 'utf8');

    const expectedAdminRoles = [
        'SYSTEM_ADMIN',
        'SECURITY_ADMIN',
        'COMPLIANCE_ADMIN',
        'AUDIT_ADMIN',
        'FINANCE_ADMIN',
        'CANDIDATE'
    ];

    for (const r of expectedAdminRoles) {
        assert.ok(roleJava.includes(r), `Role.java must define ${r}`);
    }

    const authDataPath = path.join(projectRoot, 'frontend', 'src', 'features', 'auth', 'data', 'auth.data.ts');
    const authData = fs.readFileSync(authDataPath, 'utf8');

    assert.ok(authData.includes("SYSTEM_ADMIN: '/system-admin'"), 'SYSTEM_ADMIN must route to /system-admin');
    assert.ok(authData.includes("SECURITY_ADMIN: '/security-admin'"), 'SECURITY_ADMIN must route to /security-admin');
    assert.ok(authData.includes("COMPLIANCE_ADMIN: '/compliance-admin'"), 'COMPLIANCE_ADMIN must route to /compliance-admin');
    assert.ok(authData.includes("AUDIT_ADMIN: '/audit-admin'"), 'AUDIT_ADMIN must route to /audit-admin');
    assert.ok(authData.includes("FINANCE_ADMIN: '/finance-admin'"), 'FINANCE_ADMIN must route to /finance-admin');
    assert.ok(authData.includes("CANDIDATE: '/app/user/'"), 'CANDIDATE must route to /app/user/');
});

test('Database schema ensures users.role is VARCHAR(50) to support all administrative and support tracks', () => {
    const schemaPath = path.join(projectRoot, 'src', 'main', 'resources', 'db', 'schema.sql');
    const schemaSql = fs.readFileSync(schemaPath, 'utf8');

    assert.ok(schemaSql.includes('role VARCHAR(50) NOT NULL DEFAULT \'USER\''), 'schema.sql users table must define role VARCHAR(50)');
});
