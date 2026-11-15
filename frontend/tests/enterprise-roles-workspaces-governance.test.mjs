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

test('Dedicated role directories exist under frontend/app/', () => {
    const requiredRoleDirs = [
        'support-agent',
        'support-specialist',
        'support-lead',
        'support-manager',
        'support-admin',
        'support-auditor'
    ];

    for (const dirName of requiredRoleDirs) {
        const dirPath = path.join(projectRoot, 'frontend', 'app', dirName);
        assert.ok(fs.existsSync(dirPath), `Directory frontend/app/${dirName} must exist`);
        assert.ok(fs.statSync(dirPath).isDirectory(), `frontend/app/${dirName} must be a directory`);

        const indexHtml = path.join(dirPath, 'index.html');
        const scriptJs = path.join(dirPath, 'script.js');
        const apiJs = path.join(dirPath, 'api.js');

        assert.ok(fs.existsSync(indexHtml), `${dirName}/index.html must exist`);
        assert.ok(fs.existsSync(scriptJs), `${dirName}/script.js must exist`);
        assert.ok(fs.existsSync(apiJs), `${dirName}/api.js must exist`);
    }
});

test('Login script routes all support roles to dedicated role folders instead of admin', () => {
    const loginScriptPath = path.join(projectRoot, 'frontend', 'auth', 'login', 'script.js');
    assert.ok(fs.existsSync(loginScriptPath), 'frontend/auth/login/script.js must exist');
    const script = fs.readFileSync(loginScriptPath, 'utf8');

    assert.ok(script.includes("case 'SUPPORT_AGENT':      return '/app/support-agent/';"), 'SUPPORT_AGENT must route to /app/support-agent/');
    assert.ok(script.includes("case 'SUPPORT_SPECIALIST': return '/app/support-specialist/';"), 'SUPPORT_SPECIALIST must route to /app/support-specialist/');
    assert.ok(script.includes("case 'SUPPORT_LEAD':       return '/app/support-lead/';"), 'SUPPORT_LEAD must route to /app/support-lead/');
    assert.ok(script.includes("case 'SUPPORT_MANAGER':    return '/app/support-manager/';"), 'SUPPORT_MANAGER must route to /app/support-manager/');
    assert.ok(script.includes("case 'SUPPORT_ADMIN':      return '/app/support-admin/';"), 'SUPPORT_ADMIN must route to /app/support-admin/');
    assert.ok(script.includes("case 'SUPPORT_AUDITOR':    return '/app/support-auditor/';"), 'SUPPORT_AUDITOR must route to /app/support-auditor/');
});

test('Dedicated role workspaces adhere to Vanilla HTML/CSS/JS without React/Vue/Tailwind', () => {
    const roleDirs = ['support-agent', 'support-specialist', 'support-lead', 'support-manager', 'support-admin', 'support-auditor'];

    for (const dirName of roleDirs) {
        const indexPath = path.join(projectRoot, 'frontend', 'app', dirName, 'index.html');
        const html = fs.readFileSync(indexPath, 'utf8');

        assert.strictEqual(/react(\.production)?\.min\.js/i.test(html), false, `${dirName} must not import React`);
        assert.strictEqual(/vue(\.runtime)?\.global/i.test(html), false, `${dirName} must not import Vue`);
        assert.strictEqual(/cdn\.tailwindcss\.com/i.test(html), false, `${dirName} must not import Tailwind CDN`);
    }
});

test('Dedicated role workspaces correctly link their scoped api.js and script.js', () => {
    const roleDirs = ['support-agent', 'support-specialist', 'support-lead', 'support-manager', 'support-admin', 'support-auditor'];

    for (const dirName of roleDirs) {
        const indexPath = path.join(projectRoot, 'frontend', 'app', dirName, 'index.html');
        const scriptPath = path.join(projectRoot, 'frontend', 'app', dirName, 'script.js');

        const html = fs.readFileSync(indexPath, 'utf8');
        const script = fs.readFileSync(scriptPath, 'utf8');

        assert.ok(html.includes('script.js'), `${dirName}/index.html must reference script.js`);
        assert.ok(script.includes('./api.js') || html.includes('api.js'), `${dirName} must import or link api.js`);
    }
});
