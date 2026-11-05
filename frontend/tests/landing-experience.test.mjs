import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';

test('HirrApp React Landing Experience Test Suite', async (t) => {
  const frontendDir = existsSync(join(process.cwd(), 'frontend'))
    ? join(process.cwd(), 'frontend')
    : process.cwd();
  const distDir = join(frontendDir, 'dist');

  await t.test('1. Production Build & Distribution Artifacts', () => {
    assert.equal(existsSync(distDir), true, 'frontend/dist directory must exist');
    assert.equal(existsSync(join(distDir, 'index.html')), true, 'frontend/dist/index.html must exist');

    const indexHtml = readFileSync(join(distDir, 'index.html'), 'utf-8');
    assert.match(indexHtml, /<div id="root">/, 'dist/index.html must contain #root mounting container');
    assert.match(indexHtml, /hyrrapp/, 'dist/index.html must contain hyrrapp brand title');
  });

  await t.test('2. React Application Routes & Inventory Completeness', () => {
    const routesFilePath = join(frontendDir, 'src', 'app', 'routes.tsx');
    assert.equal(existsSync(routesFilePath), true, 'routes.tsx must exist');

    const routesContent = readFileSync(routesFilePath, 'utf-8');

    const expectedPaths = [
      '/',
      '/landing/home',
      '/pricing',
      '/landing/pricing',
      '/about',
      '/landing/about',
      '/organization',
      '/landing/organization',
      '/company-register',
      '/landing/company-register',
      '/contact',
      '/landing/contact',
      '/careers',
      '/landing/careers',
      '/blog',
      '/landing/blog',
      '/guides',
      '/landing/guides',
      '/help-center',
      '/landing/help-center',
      '/templates',
      '/landing/templates',
      '/trust-center',
      '/landing/trust-center',
      '/system-status',
      '/landing/system-status',
      '/privacy',
      '/landing/privacy',
      '/terms',
      '/landing/terms',
      '/data-policy',
      '/landing/data-policy'
    ];

    expectedPaths.forEach((p) => {
      assert.ok(
        routesContent.includes(`path="${p}"`),
        `Route path "${p}" must be configured in routes.tsx`
      );
    });
  });

  await t.test('3. Accessibility & Semantic Foundation', () => {
    const appFilePath = join(frontendDir, 'src', 'app', 'App.tsx');
    const appContent = readFileSync(appFilePath, 'utf-8');

    assert.match(appContent, /skip-link/, 'App must include a skip-link for keyboard users');
    assert.match(appContent, /Skip to main content/, 'Skip-link must feature accessible descriptive text');

    const navbarFilePath = join(frontendDir, 'src', 'shared', 'components', 'Navbar.tsx');
    const navbarContent = readFileSync(navbarFilePath, 'utf-8');
    assert.match(navbarContent, /role="banner"/, 'Navbar must include semantic banner role');
    assert.match(navbarContent, /aria-label="Main Navigation"/, 'Navbar must feature accessible aria-label');
    assert.match(navbarContent, /aria-expanded/, 'Mobile toggle must declare aria-expanded state');
  });

  await t.test('4. Modal & Dialog Accessibility', () => {
    const modalFilePath = join(frontendDir, 'src', 'shared', 'components', 'AuthModal.tsx');
    const modalContent = readFileSync(modalFilePath, 'utf-8');

    assert.match(modalContent, /role="dialog"/, 'Auth modal must declare role="dialog"');
    assert.match(modalContent, /aria-modal="true"/, 'Auth modal must declare aria-modal="true"');
    assert.match(modalContent, /Escape/, 'Auth modal must handle Escape key dismiss');
  });

  await t.test('5. Non-Regression of Legacy Unmigrated Workspaces', () => {
    // Verify that legacy workspaces still exist and are untouched
    const userWorkspace = join(frontendDir, 'app', 'user', 'index.html');
    const recruiterWorkspace = join(frontendDir, 'app', 'recruiter', 'index.html');
    const authLogin = join(frontendDir, 'auth', 'login', 'index.html');

    assert.equal(existsSync(userWorkspace), true, 'app/user/index.html must remain intact');
    assert.equal(existsSync(recruiterWorkspace), true, 'app/recruiter/index.html must remain intact');
    assert.equal(existsSync(authLogin), true, 'auth/login/index.html must remain intact');
  });

  await t.test('6. Complete Elimination of Legacy Landing HTML/CSS/JS Files', () => {
    const legacyLandingDir = join(frontendDir, 'landing');
    assert.equal(
      existsSync(legacyLandingDir),
      false,
      'Legacy frontend/landing directory must be completely removed in favor of React'
    );
  });
});
