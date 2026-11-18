// SRUI-21: Complete Support Role Frontend Folder & File Structure Verification Test Suite
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

const APPROVED_SUPPORT_ROLES = [
    {
        roleId: 'SUPPORT_AGENT',
        folder: 'support-agent',
        title: 'Support Agent Workspace'
    },
    {
        roleId: 'SUPPORT_TEAM_LEAD',
        folder: 'support-team-lead',
        title: 'Support Team Lead Dashboard'
    },
    {
        roleId: 'SUPPORT_MANAGER',
        folder: 'support-manager',
        title: 'Support Manager Dashboard'
    },
    {
        roleId: 'SUPPORT_ADMIN',
        folder: 'support-admin',
        title: 'Support Platform Administration Dashboard'
    },
    {
        roleId: 'TECHNICAL_SUPPORT_SPECIALIST',
        folder: 'technical-support-specialist',
        title: 'Technical Support Specialist Dashboard'
    },
    {
        roleId: 'BILLING_SUPPORT_SPECIALIST',
        folder: 'billing-support-specialist',
        title: 'Billing Support Specialist Dashboard'
    },
    {
        roleId: 'TRUST_SAFETY_SPECIALIST',
        folder: 'trust-safety-specialist',
        title: 'Trust & Safety Specialist Dashboard'
    },
    {
        roleId: 'ESCALATION_MANAGER',
        folder: 'escalation-manager',
        title: 'Escalation Manager Dashboard'
    },
    {
        roleId: 'CUSTOMER_SUCCESS_MANAGER',
        folder: 'customer-success-manager',
        title: 'Customer Success Manager Dashboard'
    },
    {
        roleId: 'SUPPORT_QUALITY_AUDITOR',
        folder: 'support-quality-auditor',
        title: 'Support Quality Auditor Dashboard'
    }
];

test('Suite 1: Dedicated Folder & Baseline Files Completeness for 10 Approved Support Roles', () => {
    for (const roleDef of APPROVED_SUPPORT_ROLES) {
        const folderPath = path.join(projectRoot, 'frontend', 'app', roleDef.folder);
        assert.ok(fs.existsSync(folderPath), `Folder must exist: frontend/app/${roleDef.folder}`);
        assert.ok(fs.statSync(folderPath).isDirectory(), `Must be directory: frontend/app/${roleDef.folder}`);

        // 1. Entry & Dashboard HTML
        const indexHtml = path.join(folderPath, 'index.html');
        const dashHtml = path.join(folderPath, 'dashboard.html');
        assert.ok(fs.existsSync(indexHtml), `${roleDef.folder}/index.html must exist`);
        assert.ok(fs.existsSync(dashHtml), `${roleDef.folder}/dashboard.html must exist`);

        // 2. CSS Stylesheets
        const hasCss = fs.existsSync(path.join(folderPath, 'dashboard.css')) || fs.existsSync(path.join(folderPath, 'style.css'));
        assert.ok(hasCss, `${roleDef.folder} must contain dashboard.css or style.css`);

        // 3. JavaScript Behaviors
        const hasJs = fs.existsSync(path.join(folderPath, 'dashboard.js')) || fs.existsSync(path.join(folderPath, 'script.js'));
        assert.ok(hasJs, `${roleDef.folder} must contain dashboard.js or script.js`);

        // 4. API Integration Service
        const hasApi = fs.existsSync(path.join(folderPath, 'dashboard.api.js')) || fs.existsSync(path.join(folderPath, 'api.js'));
        assert.ok(hasApi, `${roleDef.folder} must contain dashboard.api.js or api.js`);
    }
});

test('Suite 2: Pure Vanilla Stack Preservation across all Support Role Workspaces', () => {
    for (const roleDef of APPROVED_SUPPORT_ROLES) {
        const dashHtmlPath = path.join(projectRoot, 'frontend', 'app', roleDef.folder, 'dashboard.html');
        const content = fs.readFileSync(dashHtmlPath, 'utf8');

        assert.strictEqual(/react(\.production)?\.min\.js/i.test(content), false, `${roleDef.folder} must not import React`);
        assert.strictEqual(/vue(\.runtime)?\.global/i.test(content), false, `${roleDef.folder} must not import Vue`);
        assert.strictEqual(/cdn\.tailwindcss\.com/i.test(content), false, `${roleDef.folder} must not import Tailwind CDN`);
    }
});

test('Suite 3: Routing & Login Navigation Integration for all 10 Roles', () => {
    const authDataPath = path.join(projectRoot, 'frontend', 'src', 'features', 'auth', 'data', 'auth.data.ts');
    const authDataContent = fs.readFileSync(authDataPath, 'utf8');

    const navbarPath = path.join(projectRoot, 'frontend', 'js', 'components', 'navbar.js');
    const navbarScript = fs.readFileSync(navbarPath, 'utf8');

    for (const roleDef of APPROVED_SUPPORT_ROLES) {
        assert.ok(
            authDataContent.includes(roleDef.roleId),
            `frontend/src/features/auth/data/auth.data.ts must route role ${roleDef.roleId}`
        );
        assert.ok(
            navbarScript.includes(roleDef.roleId),
            `frontend/js/components/navbar.js must route role ${roleDef.roleId}`
        );
    }
});

test('Suite 4: Backend Role Enum & Permission Registry Alignment', () => {
    const roleJavaPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'auth', 'entity', 'Role.java');
    const roleContent = fs.readFileSync(roleJavaPath, 'utf8');

    const supportRoleJavaPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'support', 'identity', 'entity', 'SupportRole.java');
    const supportRoleContent = fs.readFileSync(supportRoleJavaPath, 'utf8');

    const registryPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'support', 'authorization', 'entity', 'SupportRolePermissionRegistry.java');
    const registryContent = fs.readFileSync(registryPath, 'utf8');

    for (const roleDef of APPROVED_SUPPORT_ROLES) {
        assert.ok(roleContent.includes(roleDef.roleId), `Role.java must define ${roleDef.roleId}`);
        assert.ok(supportRoleContent.includes(roleDef.roleId), `SupportRole.java must define ${roleDef.roleId}`);
        assert.ok(registryContent.includes(roleDef.roleId), `SupportRolePermissionRegistry must map permissions for ${roleDef.roleId}`);
    }
});

test('Suite 5: Support Navigation Guard & Route Matrix Consistency', () => {
    const navPath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.js');
    assert.ok(fs.existsSync(navPath), 'support-nav.js must exist');
    const navContent = fs.readFileSync(navPath, 'utf8');

    assert.ok(navContent.includes('TECHNICAL_SUPPORT_SPECIALIST'), 'Navigation must recognize TECHNICAL_SUPPORT_SPECIALIST');
    assert.ok(navContent.includes('BILLING_SUPPORT_SPECIALIST'), 'Navigation must recognize BILLING_SUPPORT_SPECIALIST');
    assert.ok(navContent.includes('TRUST_SAFETY_SPECIALIST'), 'Navigation must recognize TRUST_SAFETY_SPECIALIST');
    assert.ok(navContent.includes('ESCALATION_MANAGER'), 'Navigation must recognize ESCALATION_MANAGER');
    assert.ok(navContent.includes('CUSTOMER_SUCCESS_MANAGER'), 'Navigation must recognize CUSTOMER_SUCCESS_MANAGER');
    assert.ok(navContent.includes('SUPPORT_QUALITY_AUDITOR'), 'Navigation must recognize SUPPORT_QUALITY_AUDITOR');
});

