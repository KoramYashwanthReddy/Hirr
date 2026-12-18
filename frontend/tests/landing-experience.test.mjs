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

    const navbarFilePath = join(frontendDir, 'src', 'features', 'landing', 'components', 'Navbar.tsx');
    const navbarContent = readFileSync(navbarFilePath, 'utf-8');
    assert.match(navbarContent, /role="banner"/, 'Navbar must include semantic banner role');
    assert.match(navbarContent, /aria-label="Main Navigation"/, 'Navbar must feature accessible aria-label');
    assert.match(navbarContent, /aria-expanded/, 'Mobile toggle must declare aria-expanded state');
  });

  await t.test('4. Dedicated Full-Screen Auth Routing (No Auth Modal)', () => {
    const modalFilePath = join(frontendDir, 'src', 'features', 'landing', 'components', 'AuthModal.tsx');
    assert.equal(existsSync(modalFilePath), false, 'AuthModal.tsx must be completely removed');

    const pricingGridPath = join(frontendDir, 'src', 'features', 'landing', 'components', 'pricing', 'PricingCardsGrid.tsx');
    const pricingGridContent = readFileSync(pricingGridPath, 'utf-8');
    assert.match(pricingGridContent, /to="\/auth\/register"/, 'Pricing CTAs must navigate directly to /auth/register');
  });

  await t.test('5. Non-Regression of Unmigrated & Migrated Workspaces', () => {
    const userWorkspace = join(frontendDir, 'app', 'user', 'index.html');
    const recruiterReactFeature = join(frontendDir, 'src', 'features', 'roles', 'company-roles', 'recruiter', 'index.ts');

    assert.equal(existsSync(userWorkspace), true, 'app/user/index.html must remain intact');
    assert.equal(existsSync(recruiterReactFeature), true, 'React recruiter feature must exist');
  });

  await t.test('6. Complete Elimination of Legacy Landing and Auth HTML/CSS/JS Files', () => {
    const legacyLandingDir = join(frontendDir, 'landing');
    const legacyLoginDir = join(frontendDir, 'auth', 'login');
    const legacyRegisterDir = join(frontendDir, 'auth', 'register');
    assert.equal(
      existsSync(legacyLandingDir),
      false,
      'Legacy frontend/landing directory must be completely removed in favor of React'
    );
    assert.equal(
      existsSync(legacyLoginDir),
      false,
      'Legacy frontend/auth/login directory must be completely removed in favor of React'
    );
    assert.equal(
      existsSync(legacyRegisterDir),
      false,
      'Legacy frontend/auth/register directory must be completely removed in favor of React'
    );
  });

  await t.test('7. Enterprise Privacy & Terms Compliance Architecture', () => {
    const landingDir = join(frontendDir, 'src', 'features', 'landing');

    const privacyPath = join(landingDir, 'pages', 'PrivacyPage.tsx');
    const termsPath = join(landingDir, 'pages', 'TermsPage.tsx');
    assert.equal(existsSync(privacyPath), true, 'PrivacyPage.tsx must exist');
    assert.equal(existsSync(termsPath), true, 'TermsPage.tsx must exist');

    const privacyContent = readFileSync(privacyPath, 'utf-8');
    const termsContent = readFileSync(termsPath, 'utf-8');

    // Zero inline styles invariant
    assert.equal(privacyContent.includes('style={{'), false, 'PrivacyPage must not contain inline styles');
    assert.equal(termsContent.includes('style={{'), false, 'TermsPage must not contain inline styles');

    // Data verification
    const privacyDataPath = join(landingDir, 'data', 'privacy.data.ts');
    const termsDataPath = join(landingDir, 'data', 'terms.data.ts');
    assert.equal(existsSync(privacyDataPath), true, 'privacy.data.ts must exist');
    assert.equal(existsSync(termsDataPath), true, 'terms.data.ts must exist');

    const privacyDataContent = readFileSync(privacyDataPath, 'utf-8');
    const termsDataContent = readFileSync(termsDataPath, 'utf-8');

    // Government regulations citations
    assert.match(privacyDataContent, /GDPR/, 'Privacy policy must cite GDPR');
    assert.match(privacyDataContent, /CCPA/, 'Privacy policy must cite CCPA');
    assert.match(privacyDataContent, /DPDPA/, 'Privacy policy must cite DPDPA');
    assert.match(privacyDataContent, /SOC 2/, 'Privacy policy must cite SOC 2');
    assert.match(privacyDataContent, /ISO\/IEC 27001/, 'Privacy policy must cite ISO 27001');

    assert.match(termsDataContent, /EEOC/, 'Terms of service must cite EEOC / non-discrimination');
    assert.match(termsDataContent, /Local Law 144/, 'Terms of service must cite NYC AEDT Local Law 144');
    assert.match(termsDataContent, /99\.9%/, 'Terms of service must commit to 99.9% enterprise SLA');
    assert.match(termsDataContent, /Delaware/, 'Terms of service must specify Delaware jurisdiction');
  });

  await t.test('8. Enterprise Organizations Architecture & Top Navigation', () => {
    const landingDir = join(frontendDir, 'src', 'features', 'landing');

    // 1. Navigation Item Label & Route
    const navDataPath = join(landingDir, 'data', 'navigation.data.ts');
    assert.equal(existsSync(navDataPath), true, 'navigation.data.ts must exist');
    const navContent = readFileSync(navDataPath, 'utf-8');
    assert.match(
      navContent,
      /label:\s*'Organizations',\s*href:\s*'\/organization'/,
      'Landing navbar must feature Organizations pointing to /organization'
    );
    assert.equal(
      navContent.includes("'For Companies'"),
      false,
      'Navbar must not contain legacy "For Companies" label'
    );

    // 2. OrganizationPage Structure & Invariants
    const orgPagePath = join(landingDir, 'pages', 'OrganizationPage.tsx');
    assert.equal(existsSync(orgPagePath), true, 'OrganizationPage.tsx must exist');
    const orgPageContent = readFileSync(orgPagePath, 'utf-8');
    assert.equal(
      orgPageContent.includes('style={{'),
      false,
      'OrganizationPage must not contain inline styles'
    );
    assert.ok(
      orgPageContent.split('\n').length <= 80,
      'OrganizationPage.tsx must be <= 80 lines'
    );

    // 3. Organization Sections & Data
    const orgDataPath = join(landingDir, 'data', 'organization.data.ts');
    assert.equal(existsSync(orgDataPath), true, 'organization.data.ts must exist');
    const orgDataContent = readFileSync(orgDataPath, 'utf-8');
    assert.match(orgDataContent, /45%/, 'Must include 45% time-to-hire metric');
    assert.match(orgDataContent, /Rubric-Driven Interview Scorecards/, 'Must include structured scorecards feature');
    assert.match(orgDataContent, /Pre-Verified Candidate Pipeline/, 'Must include verified sourcing feature');
    assert.match(orgDataContent, /Role-Based Team Workspaces \(RBAC\)/, 'Must include multi-role RBAC feature');

    // 4. Organization Demo Section & API Connectivity
    const demoSectionPath = join(landingDir, 'sections', 'OrganizationDemoSection.tsx');
    assert.equal(existsSync(demoSectionPath), true, 'OrganizationDemoSection.tsx must exist');
    const demoContent = readFileSync(demoSectionPath, 'utf-8');
    assert.match(demoContent, /submitContact/, 'Demo section must connect to landingApi.submitContact');
    assert.equal(demoContent.includes('style={{'), false, 'OrganizationDemoSection must not contain inline styles');
  });

  await t.test('9. Enterprise Company Registration & Workspace Onboarding Wizard Architecture', () => {
    const landingDir = join(frontendDir, 'src', 'features', 'landing');

    // 1. CompanyRegisterPage Invariants
    const pagePath = join(landingDir, 'pages', 'CompanyRegisterPage.tsx');
    assert.equal(existsSync(pagePath), true, 'CompanyRegisterPage.tsx must exist');
    const pageContent = readFileSync(pagePath, 'utf-8');
    assert.equal(pageContent.includes('style={{'), false, 'CompanyRegisterPage must not contain inline styles');
    assert.ok(
      pageContent.split('\n').length <= 250,
      `CompanyRegisterPage.tsx must be <= 250 lines (current: ${pageContent.split('\n').length})`
    );

    // 2. Modular Step Components
    const compDir = join(landingDir, 'components', 'company-register');
    const requiredComps = [
      'CompanyRegisterHeader.tsx',
      'CompanyRegisterStepIndicator.tsx',
      'CompanyRegisterFooter.tsx',
      'Step1EmailOtp.tsx',
      'Step2CompanyProfile.tsx',
      'Step3Details.tsx',
      'Step4Verification.tsx',
      'Step5TeamInvites.tsx',
      'Step6ReviewSubmit.tsx',
      'CompanyRegisterSuccessModal.tsx',
    ];
    requiredComps.forEach((compName) => {
      const compPath = join(compDir, compName);
      assert.equal(existsSync(compPath), true, `${compName} must exist`);
      const compContent = readFileSync(compPath, 'utf-8');
      assert.equal(compContent.includes('style={{'), false, `${compName} must not contain inline styles`);
      assert.ok(
        compContent.split('\n').length <= 250,
        `${compName} must be <= 250 lines (current: ${compContent.split('\n').length})`
      );
    });

    // 3. API Client & Dedicated Hook Conformance
    const apiPath = join(landingDir, 'api', 'company-register.api.ts');
    const hookPath = join(landingDir, 'hooks', 'useCompanyRegister.ts');
    assert.equal(existsSync(apiPath), true, 'company-register.api.ts must exist');
    assert.equal(existsSync(hookPath), true, 'useCompanyRegister.ts must exist');

    const apiContent = readFileSync(apiPath, 'utf-8');
    assert.match(apiContent, /\/api\/company\/register/, 'API client must call /api/company/register');
    assert.match(apiContent, /\/send-otp/, 'API client must call send-otp');
    assert.match(apiContent, /\/verify-otp/, 'API client must call verify-otp');

    // 4. Standalone Isolation in App.tsx
    const appPath = join(frontendDir, 'src', 'app', 'App.tsx');
    const appContent = readFileSync(appPath, 'utf-8');
    assert.match(
      appContent,
      /isCompanyRegisterRoute/,
      'App.tsx must isolate company register from candidate landing navbar & footer'
    );
  });
});

